package data_access.canvas;

import static use_case.find_resources.DiscoveryException.Code.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import entity.AcademicDeadline;
import entity.Announcement;
import entity.Course;
import entity.CourseResource;
import use_case.academic_analysis.AcademicDueDate;
import use_case.academic_analysis.CalendarGeneration;
import use_case.announcements.AnnouncementGateway;
import use_case.announcements.AnnouncementsException;
import use_case.ask_page.AskPageException;
import use_case.ask_page.PageContent;
import use_case.ask_page.PageGateway;
import use_case.browse_course.CourseBrowseGateway;
import use_case.browse_course.CourseNavigation;
import use_case.deadline_briefing.CalendarSourceGateway;
import use_case.deadline_briefing.DeadlineGateway;
import use_case.deadline_briefing.DeadlineReadException;
import use_case.find_resources.DiscoveryException;
import use_case.find_resources.ResourceGateway;
import use_case.find_resources.ResourceListing;

/** Canvas GET-only adapter. Tokens never leave the configured origin or enter output DTOs. */
public final class CanvasResourceGateway implements ResourceGateway, PageGateway, CourseBrowseGateway,
        AnnouncementGateway, DeadlineGateway, CalendarSourceGateway {
    private static final Pattern NEXT = Pattern.compile("<([^>]+)>;\\s*rel=\"next\"");
    private static final int MAX_PAGES = 20;
    private static final int MAX_PDF_BYTES = 4 * 1024 * 1024;
    private static final long MODULE_CACHE_NANOS = Duration.ofSeconds(30).toNanos();
    private static final ZoneId ANNOUNCEMENT_ZONE = ZoneId.of("America/Toronto");
    private final URI origin;
    private final String token;
    private final HttpClient client;
    private final Duration pdfTimeout;
    private final ObjectMapper json = new ObjectMapper();
    private final Map<Long, Map<String, PageContent>> visited = new ConcurrentHashMap<>();
    private final Map<String, CachedModule> modules = new ConcurrentHashMap<>();

    private static final class CachedModule {
        private final CourseNavigation.Listing listing;
        private final long loadedAt = System.nanoTime();

        private CachedModule(CourseNavigation.Listing listing) {
            this.listing = listing;
        }
    }

    public CanvasResourceGateway(URI origin, String token) {
        this(origin, token, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER).build());
    }

    public CanvasResourceGateway(URI origin, String token, HttpClient client) {
        this(origin, token, client, Duration.ofSeconds(20));
    }

    CanvasResourceGateway(URI origin, String token, HttpClient client, Duration pdfTimeout) {
        final boolean local = "http".equals(origin.getScheme()) && "127.0.0.1".equals(origin.getHost());
        if ((!"https".equals(origin.getScheme()) && !local) || origin.getHost() == null
                || origin.getUserInfo() != null || origin.getQuery() != null || origin.getFragment() != null
                || !(origin.getPath().isEmpty() || "/".equals(origin.getPath()))
                || token == null || token.isBlank() || token.contains("\n") || token.contains("\r")
                || client.followRedirects() != HttpClient.Redirect.NEVER) {
            throw new IllegalArgumentException("Canvas requires an HTTPS origin and a local credential.");
        }
        this.origin = origin.resolve("/"); this.token = token; this.client = client;
        this.pdfTimeout = pdfTimeout;
    }

    @Override
    public List<Course> listCourses() throws DiscoveryException {
        final List<String> warnings = new ArrayList<>();
        final Set<Long> active = new HashSet<>();
        for (JsonNode item : getAll("/api/v1/courses?enrollment_state=active&per_page=100", warnings)) {
            active.add(positiveId(item, "id"));
        }
        final List<Course> courses = new ArrayList<>();
        final Set<Long> seen = new HashSet<>();
        for (JsonNode item : getAll("/api/v1/users/self/favorites/courses?per_page=100", warnings)) {
            final long id = positiveId(item, "id");
            if (active.contains(id) && "available".equals(item.path("workflow_state").asText()) && seen.add(id)) {
                courses.add(new Course(id, required(item, "name"), item.path("course_code").asText("")));
            }
        }
        if (!warnings.isEmpty()) {
            throw new DiscoveryException(UNAVAILABLE);
        }
        return List.copyOf(courses);
    }

    @Override
    public ResourceListing listResources(long courseId) throws DiscoveryException {
        if (listCourses().stream().noneMatch(c -> c.getId() == courseId)) {
            throw new DiscoveryException(PERMISSION_DENIED);
        }
        final List<CourseResource> resources = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();
        int successfulSections = 0;
        DiscoveryException firstFailure = null;
        for (CourseResource.Type type : List.of(CourseResource.Type.PAGE, CourseResource.Type.FILE)) {
            final String section = type == CourseResource.Type.PAGE ? "pages" : "files";
            try {
                resources.addAll(readDirectory(courseId, type, warnings));
                successfulSections++;
            }
            catch (DiscoveryException exception) {
                if (exception.getCode() == INVALID_RESPONSE) {
                    throw exception;
                }
                if (firstFailure == null) {
                    firstFailure = exception;
                }
                warnings.add(section + " could not be listed (" + exception.getCode() + "). Results are incomplete.");
            }
        }
        if (successfulSections == 0) {
            throw firstFailure;
        }
        return new ResourceListing(resources, warnings);
    }

    private List<CourseResource> readDirectory(long courseId, CourseResource.Type type, List<String> warnings)
            throws DiscoveryException {
        final boolean pages = type == CourseResource.Type.PAGE;
        final String path = "/courses/" + courseId + (pages ? "/pages" : "/files");
        final List<CourseResource> resources = new ArrayList<>();
        for (JsonNode item : getAll("/api/v1" + path + "?per_page=100", warnings)) {
            if (item.path("locked_for_user").asBoolean() || item.path("hidden_for_user").asBoolean()
                    || (pages && !item.path("published").asBoolean(true))) {
                        continue;
                    }
            final String id = pages ? required(item, "url") : Long.toString(positiveId(item, "id"));
            if (!PageContent.isValidSlug(id)) {
                throw new DiscoveryException(INVALID_RESPONSE);
            }
            resources.add(new CourseResource(id, courseId, required(item, pages ? "title" : "display_name"), type,
                    source(path + "/" + id), List.of(), pages ? "text/html" : item.path("content-type").asText("")));
        }
        return resources;
    }

    @Override
    public CourseNavigation.Listing listSection(long courseId, CourseNavigation.Section section)
            throws DiscoveryException {
        if (courseId <= 0) {
            throw new DiscoveryException(INVALID_INPUT);
        }
        final List<String> warnings = new ArrayList<>();
        final List<CourseNavigation.Entry> entries = new ArrayList<>();
        if (section == CourseNavigation.Section.MODULES) {
            for (JsonNode module : getAll("/api/v1/courses/" + courseId + "/modules?per_page=100", warnings)) {
                if (module.path("published").asBoolean(true)) {
                    entries.add(new CourseNavigation.Entry(required(module, "name"), positiveId(module, "id"), 0, null));
                }
            }
        }
        else {
            final CourseResource.Type type = section == CourseNavigation.Section.PAGES
                    ? CourseResource.Type.PAGE : CourseResource.Type.FILE;
            for (CourseResource resource : readDirectory(courseId, type, warnings)) {
                entries.add(new CourseNavigation.Entry(resource.getTitle(), 0, 0,
                        origin.resolve(resource.getSourceUrl().getRawPath()), resource.getMediaType()));
            }
        }
        return new CourseNavigation.Listing(entries, warnings);
    }

    @Override
    public CourseNavigation.Listing listModuleItems(long courseId, long moduleId) throws DiscoveryException {
        if (courseId <= 0 || moduleId <= 0) {
            throw new DiscoveryException(INVALID_INPUT);
        }
        final String course = "/courses/" + courseId;
        final String cacheKey = course + "/modules/" + moduleId;
        final CachedModule cached = modules.get(cacheKey);
        if (cached != null && System.nanoTime() - cached.loadedAt < MODULE_CACHE_NANOS) {
            return cached.listing;
        }
        final List<String> warnings = new ArrayList<>();
        final List<CourseNavigation.Entry> entries = new ArrayList<>();
        for (JsonNode item : getAll("/api/v1" + course + "/modules/" + moduleId + "/items?per_page=100", warnings)) {
            if (!item.path("published").asBoolean(true)) {
                continue;
            }
            final String type = required(item, "type");
            URI target = null;
            if (!"SubHeader".equals(type) && !item.path("locked_for_user").asBoolean()) {
                String path = course + "/modules/items/" + positiveId(item, "id");
                final String slug = item.path("page_url").asText("");
                if ("Page".equals(type) && PageContent.isValidSlug(slug)) {
                    path = course + "/pages/" + slug;
                }
                if ("File".equals(type) && item.path("content_id").asLong() > 0) {
                    path = course + "/files/" + item.path("content_id").asLong();
                }
                try {
                    target = new URI(origin.getScheme(), origin.getAuthority(), path, null, null);
                }
                catch (URISyntaxException exception) {
                    throw new DiscoveryException(INVALID_RESPONSE);
                }
            }
            entries.add(new CourseNavigation.Entry(required(item, "title"), 0,
                    Math.max(0, Math.min(20, item.path("indent").asInt())), target));
        }
        final CourseNavigation.Listing listing = new CourseNavigation.Listing(entries, warnings);
        if (warnings.isEmpty()) {
            if (modules.size() >= 256) {
                modules.clear();
            }
            modules.put(cacheKey, new CachedModule(listing));
        }
        return listing;
    }

    @Override
    public PageContent readPage(long courseId, String slug) throws AskPageException {
        if (courseId <= 0 || !PageContent.isValidSlug(slug)) {
            throw new AskPageException(AskPageException.Code.INVALID_INPUT);
        }
        try {
            if (listCourses().stream().noneMatch(course -> course.getId() == courseId)) {
                throw new AskPageException(AskPageException.Code.PERMISSION_DENIED);
            }
        }
        catch (DiscoveryException exception) {
            throw new AskPageException(exception.getCode() == PERMISSION_DENIED
                    ? AskPageException.Code.PERMISSION_DENIED : AskPageException.Code.PAGE_UNAVAILABLE);
        }
        try {
            return readCoursePage(courseId, slug);
        }
        catch (DiscoveryException exception) {
            final AskPageException.Code code;
            switch (exception.getCode()) {
                case PERMISSION_DENIED: code = AskPageException.Code.PERMISSION_DENIED; break;
                case INVALID_RESPONSE: code = AskPageException.Code.INVALID_RESPONSE; break;
                default: code = AskPageException.Code.PAGE_UNAVAILABLE;
            }
            throw new AskPageException(code);
        }
    }

    @Override
    public Home readHome(long courseId) throws DiscoveryException {
        if (courseId <= 0) {
            throw new DiscoveryException(INVALID_INPUT);
        }
        final String path = "/courses/" + courseId;
        final JsonNode item = courseMetadata(courseId);
        final Course course = new Course(courseId, required(item, "name"), item.path("course_code").asText(""));
        final String defaultView = item.path("default_view").asText("");
        PageContent front = null;
        DiscoveryException.Code frontPageFailure = null;
        if ("wiki".equals(defaultView)) {
            try {
                front = readPageObject(courseId, getObject("/api/v1" + path + "/front_page"), null);
            }
            catch (DiscoveryException exception) {
                frontPageFailure = exception.getCode();
            }
        }
        final List<String> warnings = new ArrayList<>();
        List<CourseNavigation.Tab> tabs;
        try {
            tabs = readTabs(courseId, warnings);
        }
        catch (DiscoveryException exception) {
            tabs = List.of();
            warnings.add("Canvas course navigation could not be loaded. Reopen the course to retry.");
        }
        if (front == null && !"modules".equals(defaultView)) {
            tabs = fallbackTabs(courseId, tabs);
        }
        return new Home(course, defaultView, origin.resolve(path), front, frontPageFailure, tabs,
                String.join(" ", warnings));
    }

    private List<CourseNavigation.Tab> fallbackTabs(long courseId, List<CourseNavigation.Tab> current) {
        final List<CourseNavigation.Tab> tabs = new ArrayList<>(current);
        for (CourseNavigation.Section section : CourseNavigation.Section.values()) {
            if (tabs.stream().anyMatch(tab -> tab.section == section)) {
                continue;
            }
            try {
                if (!listSection(courseId, section).entries.isEmpty()) {
                    final String id = section.name().toLowerCase(java.util.Locale.ROOT);
                    final String title = Character.toUpperCase(id.charAt(0)) + id.substring(1);
                    tabs.add(new CourseNavigation.Tab(id, title, section,
                            origin.resolve("/courses/" + courseId + "/" + id)));
                }
            }
            catch (DiscoveryException ignored) {
                // A fallback section appears only when Canvas confirms it contains visible items.
            }
        }
        return tabs;
    }

    private List<CourseNavigation.Tab> readTabs(long courseId, List<String> warnings) throws DiscoveryException {
        final List<CourseNavigation.Tab> tabs = new ArrayList<>();
        final Set<String> seen = new HashSet<>();
        for (JsonNode item : getAll("/api/v1/courses/" + courseId + "/tabs?per_page=100", warnings)) {
            final String visibility = item.path("visibility").asText("");
            if (item.path("hidden").asBoolean() || "none".equals(visibility) || "admins".equals(visibility)) {
                continue;
            }
            final String id = required(item, "id");
            if (!seen.add(id)) {
                continue;
            }
            final String title = required(item, "label");
            final String url = required(item, "html_url");
            final URI target;
            try {
                target = origin.resolve(url);
            }
            catch (IllegalArgumentException exception) {
                warnings.add("A Canvas navigation link could not be read.");
                continue;
            }
            final boolean https = "https".equalsIgnoreCase(target.getScheme());
            final boolean local = origin.getAuthority().equals(target.getAuthority())
                    && origin.getScheme().equals(target.getScheme());
            if (!(https || local) || target.getHost() == null || target.getUserInfo() != null) {
                continue;
            }
            CourseNavigation.Section section = null;
            if (local) {
                switch (id) {
                    case "modules": section = CourseNavigation.Section.MODULES; break;
                    case "wiki":
                    case "pages": section = CourseNavigation.Section.PAGES; break;
                    case "files": section = CourseNavigation.Section.FILES; break;
                    default: break;
                }
            }
            tabs.add(new CourseNavigation.Tab(id, title, section, target));
        }
        return tabs;
    }

    void verifyCourseAccess(long courseId) throws DiscoveryException {
        courseMetadata(courseId);
    }

    @Override
    public List<Announcement> listAnnouncements(long courseId, LocalDate startDate, LocalDate endDate)
            throws AnnouncementsException {
        if (courseId <= 0 || startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new AnnouncementsException(AnnouncementsException.Code.INVALID_INPUT);
        }
        final Instant start;
        final Instant end;
        try {
            start = startDate.atStartOfDay(ANNOUNCEMENT_ZONE).toInstant();
            end = endDate.plusDays(1).atStartOfDay(ANNOUNCEMENT_ZONE).toInstant();
        }
        catch (DateTimeException exception) {
            throw new AnnouncementsException(AnnouncementsException.Code.INVALID_INPUT);
        }
        try {
            final JsonNode course = courseMetadata(courseId);
            final String name = required(course, "name");
            final String courseCode = course.path("course_code").asText("");
            final String context = "course_" + courseId;
            final String path = "/api/v1/announcements?context_codes%5B%5D=" + context
                    + "&active_only=true&start_date=" + start + "&end_date=" + end + "&per_page=100";
            final List<Announcement> announcements = new ArrayList<>();
            final Set<Long> seen = new HashSet<>();
            for (JsonNode item : completeAcademicList(path)) {
                if (!context.equals(required(item, "context_code"))) {
                    throw new DiscoveryException(INVALID_RESPONSE);
                }
                final Instant posted = timestamp(item, "posted_at");
                if (posted.isBefore(start) || !posted.isBefore(end)) {
                    continue;
                }
                final long id = positiveId(item, "id");
                if (seen.add(id)) {
                    announcements.add(new Announcement(Long.toString(id), courseId, name, courseCode, posted,
                            required(item, "title"), required(item, "message"),
                            source("/courses/" + courseId + "/discussion_topics/" + id)));
                }
            }
            announcements.sort(Comparator.comparing(Announcement::getTime).reversed());
            return List.copyOf(announcements);
        }
        catch (DiscoveryException failure) {
            switch (failure.getCode()) {
                case PERMISSION_DENIED:
                    throw new AnnouncementsException(AnnouncementsException.Code.PERMISSION_DENIED);
                case INVALID_RESPONSE:
                    throw new AnnouncementsException(AnnouncementsException.Code.INVALID_RESPONSE);
                default:
                    throw new AnnouncementsException(
                            AnnouncementsException.Code.ANNOUNCEMENTS_UNAVAILABLE);
            }
        }
    }

    @Override
    public List<AcademicDeadline> listAssignmentDeadlines(long courseId) throws DeadlineReadException {
        if (courseId <= 0) {
            throw new DeadlineReadException(DeadlineReadException.Code.INVALID_INPUT);
        }
        try {
            verifyCourseAccess(courseId);
            final String path = "/courses/" + courseId + "/assignments";
            final List<AcademicDeadline> deadlines = new ArrayList<>();
            final Set<Long> seen = new HashSet<>();
            for (JsonNode item : completeAcademicList("/api/v1" + path + "?override_assignment_dates=true&per_page=100")) {
                if (positiveId(item, "course_id") != courseId) {
                    throw new DiscoveryException(INVALID_RESPONSE);
                }
                if (!item.path("published").asBoolean(true) || !item.hasNonNull("due_at")) {
                    continue;
                }
                final long id = positiveId(item, "id");
                if (seen.add(id)) {
                    deadlines.add(new AcademicDeadline(id, courseId, required(item, "name"),
                            timestamp(item, "due_at"), source(path + "/" + id)));
                }
            }
            deadlines.sort(Comparator.comparing(AcademicDeadline::getDueAt).thenComparingLong(AcademicDeadline::getId));
            return List.copyOf(deadlines);
        }
        catch (DiscoveryException failure) {
            switch (failure.getCode()) {
                case PERMISSION_DENIED: throw new DeadlineReadException(DeadlineReadException.Code.PERMISSION_DENIED);
                case INVALID_RESPONSE: throw new DeadlineReadException(DeadlineReadException.Code.INVALID_RESPONSE);
                default: throw new DeadlineReadException(DeadlineReadException.Code.ASSIGNMENTS_UNAVAILABLE);
            }
        }
    }

    private List<JsonNode> completeAcademicList(String path) throws DiscoveryException {
        final List<String> warnings = new ArrayList<>();
        final List<JsonNode> items = getAll(path, warnings);
        if (!warnings.isEmpty()) {
            throw new DiscoveryException(UNAVAILABLE);
        }
        return items;
    }

    private static Instant timestamp(JsonNode item, String field) throws DiscoveryException {
        try {
            return OffsetDateTime.parse(required(item, field)).toInstant();
        }
        catch (DateTimeException exception) {
            throw new DiscoveryException(INVALID_RESPONSE);
        }
    }

    private JsonNode courseMetadata(long courseId) throws DiscoveryException {
        if (courseId <= 0) {
            throw new DiscoveryException(INVALID_INPUT);
        }
        final JsonNode course = getObject("/api/v1/courses/" + courseId);
        if (positiveId(course, "id") != courseId) {
            throw new DiscoveryException(INVALID_RESPONSE);
        }
        return course;
    }

    @Override
    public PageContent readCoursePage(long courseId, String slug) throws DiscoveryException {
        if (courseId <= 0 || !PageContent.isValidSlug(slug)) {
            throw new DiscoveryException(INVALID_INPUT);
        }
        final PageContent page = readPageObject(courseId, getObject("/api/v1/courses/" + courseId + "/pages/" + slug), slug);
        final Map<String, PageContent> coursePages = visited.computeIfAbsent(courseId, ignored -> new ConcurrentHashMap<>());
        if (coursePages.size() < 100 || coursePages.containsKey(slug)) {
            coursePages.put(slug, page);
        }
        return page;
    }

    List<PageContent> visitedPages(long courseId) {
        final List<PageContent> pages = new ArrayList<>(visited.getOrDefault(courseId, Map.of()).values());
        pages.sort(Comparator.comparing(page -> page.slug));
        return List.copyOf(pages);
    }

    URI resolveCourseLink(PageContent page, String address) {
        try {
            final URI link = origin.resolve(page.source.getRawPath()).resolve(address.replace(" ", "%20")).normalize();
            if (!origin.getScheme().equalsIgnoreCase(link.getScheme())
                    || !origin.getAuthority().equalsIgnoreCase(link.getAuthority()) || link.getUserInfo() != null) {
                return null;
            }
            return link;
        }
        catch (IllegalArgumentException exception) {
            return null;
        }
    }

    JsonNode readFileMetadata(long courseId, long fileId) throws DiscoveryException {
        final JsonNode file = getObject("/api/v1/courses/" + courseId + "/files/" + fileId);
        if (positiveId(file, "id") != fileId) {
            throw new DiscoveryException(INVALID_RESPONSE);
        }
        if (file.path("locked_for_user").asBoolean() || file.path("hidden_for_user").asBoolean()) {
            throw new DiscoveryException(PERMISSION_DENIED);
        }
        return file;
    }

    byte[] downloadPdf(JsonNode file) throws DiscoveryException {
        if (!"application/pdf".equalsIgnoreCase(file.path("content-type").asText())) {
            throw new DiscoveryException(INVALID_INPUT);
        }
        if (file.path("size").asLong(0) > MAX_PDF_BYTES) {
            throw new DiscoveryException(UNAVAILABLE);
        }
        try {
            URI target = origin.resolve(required(file, "url"));
            final long deadline = System.nanoTime() + pdfTimeout.toNanos();
            for (int redirect = 0; redirect <= 3; redirect++) {
                final boolean sameOrigin = origin.getScheme().equalsIgnoreCase(target.getScheme())
                        && origin.getAuthority().equalsIgnoreCase(target.getAuthority());
                if ((!sameOrigin && !"https".equalsIgnoreCase(target.getScheme()))
                        || target.getHost() == null || target.getUserInfo() != null) {
                    throw new DiscoveryException(INVALID_RESPONSE);
                }
                final HttpRequest.Builder request = HttpRequest.newBuilder(target).GET();
                if (sameOrigin) {
                    request.header("Authorization", "Bearer " + token);
                }
                final HttpResponse<byte[]> response = readPdfResponse(request.build(), deadline);
                final int status = response.statusCode();
                if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                    final String location = response.headers().firstValue("Location").orElse("");
                    if (location.isBlank()) {
                        throw new DiscoveryException(INVALID_RESPONSE);
                    }
                    target = target.resolve(location);
                    continue;
                }
                if (status == 401 || status == 403) {
                    throw new DiscoveryException(PERMISSION_DENIED);
                }
                if (status != 200) {
                    throw new DiscoveryException(UNAVAILABLE);
                }
                return response.body();
            }
            throw new DiscoveryException(UNAVAILABLE);
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new DiscoveryException(DISCONNECTED);
        }
        catch (IllegalArgumentException exception) {
            throw new DiscoveryException(INVALID_RESPONSE);
        }
        catch (ExecutionException | TimeoutException exception) {
            throw new DiscoveryException(DISCONNECTED);
        }
    }

    private HttpResponse<byte[]> readPdfResponse(HttpRequest request, long deadline)
            throws TimeoutException, InterruptedException, ExecutionException {
        final long remaining = deadline - System.nanoTime();
        if (remaining <= 0) {
            throw new TimeoutException();
        }
        final PdfBody body = new PdfBody();
        final var pending = client.sendAsync(request, ignored -> body);
        try {
            return pending.get(remaining, TimeUnit.NANOSECONDS);
        }
        finally {
            if (!pending.isDone()) {
                body.cancel();
                pending.cancel(true);
            }
        }
    }

    private static final class PdfBody implements HttpResponse.BodySubscriber<byte[]> {
        private final CompletableFuture<byte[]> result = new CompletableFuture<>();
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private Flow.Subscription subscription;

        @Override public CompletionStage<byte[]> getBody() {
            return result;
        }

        @Override public synchronized void onSubscribe(Flow.Subscription value) {
            subscription = value;
            if (result.isDone()) {
                value.cancel();
            }
            else {
                value.request(1);
            }
        }

        @Override public synchronized void onNext(List<ByteBuffer> buffers) {
            if (result.isDone()) {
                return;
            }
            for (ByteBuffer buffer : buffers) {
                if (buffer.remaining() > MAX_PDF_BYTES - bytes.size()) {
                    result.completeExceptionally(new IOException("PDF exceeded the download size limit."));
                    subscription.cancel();
                    return;
                }
                final byte[] chunk = new byte[buffer.remaining()];
                buffer.get(chunk);
                bytes.write(chunk, 0, chunk.length);
            }
            subscription.request(1);
        }

        @Override public void onError(Throwable error) {
            result.completeExceptionally(error);
        }
        @Override public synchronized void onComplete() {
            result.complete(bytes.toByteArray());
        }

        synchronized void cancel() {
            result.cancel(false);
            if (subscription != null) {
                subscription.cancel();
            }
        }
    }

    private PageContent readPageObject(long courseId, JsonNode page, String expectedSlug) throws DiscoveryException {
        if (page.path("locked_for_user").asBoolean() || !page.path("published").asBoolean(true)) {
            throw new DiscoveryException(PERMISSION_DENIED);
        }
        final String slug = required(page, "url");
        if (!PageContent.isValidSlug(slug) || (expectedSlug != null && !expectedSlug.equals(slug))) {
            throw new DiscoveryException(INVALID_RESPONSE);
        }
        return new PageContent(courseId, slug, required(page, "title"), required(page, "body"),
                source("/courses/" + courseId + "/pages/" + slug));
    }

    private JsonNode getObject(String path) throws DiscoveryException {
        try {
            final URI endpoint = new URI(origin.getScheme(), origin.getAuthority(), path, null, null);
            final HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + token).header("Accept", "application/json").GET().build();
            final HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            final int status = response.statusCode();
            if (status == 401 || status == 403) {
                throw new DiscoveryException(PERMISSION_DENIED);
            }
            if (status != 200) {
                throw new DiscoveryException(UNAVAILABLE);
            }
            final JsonNode item = json.readTree(response.body());
            if (item == null || !item.isObject()) {
                throw new DiscoveryException(INVALID_RESPONSE);
            }
            return item;
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new DiscoveryException(DISCONNECTED);
        }
        catch (com.fasterxml.jackson.core.JsonProcessingException | URISyntaxException exception) {
            throw new DiscoveryException(INVALID_RESPONSE);
        }
        catch (IOException exception) {
            throw new DiscoveryException(DISCONNECTED);
        }
    }

    URI source(String path) throws DiscoveryException {
        try {
            // In production this is HTTPS. Local fixture origins use a synthetic HTTPS source.
            final int port = "https".equals(origin.getScheme()) ? origin.getPort() : -1;
            return new URI("https", null, origin.getHost(), port, path, null, null);
        }
        catch (URISyntaxException exception) {
            throw new DiscoveryException(INVALID_RESPONSE);
        }
    }

    private List<JsonNode> getAll(String path, List<String> warnings) throws DiscoveryException {
        URI next = origin.resolve(path);
        final String allowedPath = next.getPath();
        final List<JsonNode> items = new ArrayList<>();
        final Set<URI> visited = new HashSet<>();
        for (int page = 0; next != null && page < MAX_PAGES; page++) {
            if (!origin.getScheme().equals(next.getScheme()) || !origin.getAuthority().equals(next.getAuthority())
                    || !allowedPath.equals(next.getPath()) || next.getUserInfo() != null || next.getFragment() != null
                    || !visited.add(next)) {
                        throw new DiscoveryException(INVALID_RESPONSE);
                    }
            try {
                final HttpRequest request = HttpRequest.newBuilder(next).timeout(Duration.ofSeconds(20))
                        .header("Authorization", "Bearer " + token).header("Accept", "application/json").GET().build();
                final HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                final int status = response.statusCode();
                if (status == 401 || status == 403) {
                    throw new DiscoveryException(PERMISSION_DENIED);
                }
                if (status != 200) {
                    throw new DiscoveryException(UNAVAILABLE);
                }
                final JsonNode body;
                try {
                    body = json.readTree(response.body());
                }
                catch (IOException exception) {
                    throw new DiscoveryException(INVALID_RESPONSE);
                }
                if (body == null || !body.isArray()) {
                    throw new DiscoveryException(INVALID_RESPONSE);
                }
                body.forEach(items::add);
                final Matcher matcher = NEXT.matcher(String.join(",", response.headers().allValues("Link")));
                next = matcher.find() ? origin.resolve(matcher.group(1)) : null;
            }
            catch (InterruptedException exception) {
                Thread.currentThread().interrupt(); throw new DiscoveryException(DISCONNECTED);
            }
            catch (IOException exception) {
                throw new DiscoveryException(DISCONNECTED);
            }
            catch (IllegalArgumentException exception) {
                throw new DiscoveryException(INVALID_RESPONSE);
            }
        }
        if (next != null) {
            warnings.add("Listing reached the 20-page limit. Results are incomplete.");
        }
        return items;
    }

    private static long positiveId(JsonNode item, String key) throws DiscoveryException {
        if (!item.path(key).isIntegralNumber() || !item.path(key).canConvertToLong() || item.path(key).asLong() <= 0) {
            throw new DiscoveryException(INVALID_RESPONSE);
        }
        return item.path(key).asLong();
    }

    private static String required(JsonNode item, String key) throws DiscoveryException {
        if (!item.path(key).isTextual() || item.path(key).asText().isBlank()) {
            throw new DiscoveryException(INVALID_RESPONSE);
        }
        return item.path(key).asText();
    }


    @Override
    public List<CalendarSourceGateway.SourceRecord> listSyllabusSources(
            long courseId) throws DeadlineReadException {

        if (courseId <= 0) {
            throw new DeadlineReadException(
                    DeadlineReadException.Code.INVALID_INPUT);
        }

        try {
            verifyCourseAccess(courseId);

            final JsonNode course = getObjectWithQuery(
                    "/api/v1/courses/" + courseId
                            + "?include%5B%5D=syllabus_body");

            if (positiveId(course, "id") != courseId) {
                throw new DiscoveryException(INVALID_RESPONSE);
            }

            final String body = course.path("syllabus_body").asText("");
            final String text = Jsoup.parseBodyFragment(body).text();

            if (text.isBlank()) {
                return List.of();
            }

            final CalendarGeneration.Source calendarSource =
                    new CalendarGeneration.Source(
                            "canvas:syllabus:" + courseId,
                            CalendarGeneration.SourceKind.SYLLABUS,
                            courseId,
                            "Course Syllabus",
                            text,
                            null,
                            null
                    );

            return List.of(
                    new CalendarSourceGateway.SourceRecord(
                            calendarSource,
                            source("/courses/" + courseId
                                    + "/assignments/syllabus")
                    )
            );

        }
        catch (DiscoveryException exception) {
            throw calendarSourceFailure(exception);
        }
    }

    @Override
    public List<CalendarSourceGateway.SourceRecord> listCanvasTodoSources(
            long courseId) throws DeadlineReadException {

        if (courseId <= 0) {
            throw new DeadlineReadException(
                    DeadlineReadException.Code.INVALID_INPUT);
        }

        try {
            verifyCourseAccess(courseId);

            final List<CalendarSourceGateway.SourceRecord> results =
                    new ArrayList<>();

            final Set<Long> seen = new HashSet<>();

            final String path = "/api/v1/courses/" + courseId
                    + "/todo?per_page=100";

            for (JsonNode item : completeAcademicList(path)) {

                final JsonNode assignment = item.path("assignment");

                if (!assignment.isObject()) {
                    continue;
                }

                if (positiveId(assignment, "course_id") != courseId) {
                    throw new DiscoveryException(INVALID_RESPONSE);
                }

                final long id = positiveId(assignment, "id");

                if (!seen.add(id)) {
                    continue;
                }

                final String title = required(assignment, "name");

                final String text = Jsoup.parseBodyFragment(
                        assignment.path("description").asText("")
                ).text();

                AcademicDueDate due = null;

                if (assignment.hasNonNull("due_at")) {
                    due = AcademicDueDate.at(
                            timestamp(assignment, "due_at")
                                    .atOffset(java.time.ZoneOffset.UTC)
                    );
                }

                final CalendarGeneration.Source calendarSource =
                        new CalendarGeneration.Source(
                                "canvas:todo:" + courseId + ":" + id,
                                CalendarGeneration.SourceKind.CANVAS_TODO,
                                courseId,
                                title,
                                text,
                                due,
                                null
                        );

                results.add(
                        new CalendarSourceGateway.SourceRecord(
                                calendarSource,
                                source("/courses/" + courseId
                                        + "/assignments/" + id)
                        )
                );
            }

            return List.copyOf(results);

        }
        catch (DiscoveryException exception) {
            throw calendarSourceFailure(exception);
        }
    }

    private static DeadlineReadException calendarSourceFailure(
            DiscoveryException exception) {

        switch (exception.getCode()) {
            case PERMISSION_DENIED:
                return new DeadlineReadException(
                        DeadlineReadException.Code.PERMISSION_DENIED);

            case INVALID_RESPONSE:
                return new DeadlineReadException(
                        DeadlineReadException.Code.INVALID_RESPONSE);

            default:
                return new DeadlineReadException(
                        DeadlineReadException.Code.ASSIGNMENTS_UNAVAILABLE);
        }
    }

    private JsonNode getObjectWithQuery(String path)
            throws DiscoveryException {

        final URI endpoint = origin.resolve(path);

        if (!origin.getScheme().equals(endpoint.getScheme())
                || !origin.getAuthority().equals(endpoint.getAuthority())
                || endpoint.getUserInfo() != null
                || endpoint.getFragment() != null) {

            throw new DiscoveryException(INVALID_RESPONSE);
        }

        try {
            final HttpRequest request = HttpRequest.newBuilder(endpoint)
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            final HttpResponse<String> response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() == 401
                    || response.statusCode() == 403) {
                throw new DiscoveryException(PERMISSION_DENIED);
            }

            if (response.statusCode() != 200) {
                throw new DiscoveryException(UNAVAILABLE);
            }

            final JsonNode result = json.readTree(response.body());

            if (result == null || !result.isObject()) {
                throw new DiscoveryException(INVALID_RESPONSE);
            }

            return result;

        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new DiscoveryException(DISCONNECTED);

        }
        catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new DiscoveryException(INVALID_RESPONSE);

        }
        catch (IOException exception) {
            throw new DiscoveryException(DISCONNECTED);
        }
    }

}
