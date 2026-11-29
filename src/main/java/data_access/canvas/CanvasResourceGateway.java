package data_access.canvas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import use_case.ask_page.PageGateway;
import use_case.ask_page.PageContent;
import use_case.ask_page.AskPageException;
import use_case.browse_course.CourseBrowseGateway;
import use_case.browse_course.CourseNavigation;
import entity.Course;
import entity.CourseResource;
import use_case.find_resources.DiscoveryException;
import use_case.find_resources.ResourceGateway;
import use_case.find_resources.ResourceListing;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static use_case.find_resources.DiscoveryException.Code.*;

/** Canvas GET-only adapter. Tokens never leave the configured origin or enter output DTOs. */
public final class CanvasResourceGateway implements ResourceGateway, PageGateway, CourseBrowseGateway {
    private static final Pattern NEXT = Pattern.compile("<([^>]+)>;\\s*rel=\"next\"");
    private static final int MAX_PAGES = 20;
    private final URI origin;
    private final String token;
    private final HttpClient client;
    private final ObjectMapper json = new ObjectMapper();

    public CanvasResourceGateway(URI origin, String token) {
        this(origin, token, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER).build());
    }
    public CanvasResourceGateway(URI origin, String token, HttpClient client) {
        boolean local = "http".equals(origin.getScheme()) && "127.0.0.1".equals(origin.getHost());
        if ((!"https".equals(origin.getScheme()) && !local) || origin.getHost() == null
                || origin.getUserInfo() != null || origin.getQuery() != null || origin.getFragment() != null
                || !(origin.getPath().isEmpty() || "/".equals(origin.getPath()))
                || token == null || token.isBlank() || token.contains("\n") || token.contains("\r")
                || client.followRedirects() != HttpClient.Redirect.NEVER) {
            throw new IllegalArgumentException("Canvas requires an HTTPS origin and a local credential.");
        }
        this.origin = origin.resolve("/"); this.token = token; this.client = client;
    }
    @Override
    public List<Course> listCourses() throws DiscoveryException {
        List<String> warnings = new ArrayList<>();
        Set<Long> active = new HashSet<>();
        for (JsonNode item : getAll("/api/v1/courses?enrollment_state=active&per_page=100", warnings)) {
            active.add(positiveId(item, "id"));
        }
        List<Course> courses = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (JsonNode item : getAll("/api/v1/users/self/favorites/courses?per_page=100", warnings)) {
            long id = positiveId(item, "id");
            if (active.contains(id) && "available".equals(item.path("workflow_state").asText()) && seen.add(id)) {
                courses.add(new Course(id, required(item, "name"), item.path("course_code").asText("")));
            }
        }
        if (!warnings.isEmpty()) { throw new DiscoveryException(UNAVAILABLE); }
        return List.copyOf(courses);
    }
    @Override
    public ResourceListing listResources(long courseId) throws DiscoveryException {
        if (listCourses().stream().noneMatch(c -> c.getId() == courseId)) {
            throw new DiscoveryException(PERMISSION_DENIED);
        }
        List<CourseResource> resources = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        int successfulSections = 0;
        DiscoveryException firstFailure = null;
        for (CourseResource.Type type : CourseResource.Type.values()) {
            String section = type == CourseResource.Type.PAGE ? "pages" : "files";
            try {
                resources.addAll(readDirectory(courseId, type, warnings));
                successfulSections++;
            }
            catch (DiscoveryException exception) {
                if (exception.getCode() == INVALID_RESPONSE) { throw exception; }
                if (firstFailure == null) { firstFailure = exception; }
                warnings.add(section + " could not be listed (" + exception.getCode() + "). Results are incomplete.");
            }
        }
        if (successfulSections == 0) { throw firstFailure; }
        return new ResourceListing(resources, warnings);
    }

    private List<CourseResource> readDirectory(long courseId, CourseResource.Type type, List<String> warnings)
            throws DiscoveryException {
        boolean pages = type == CourseResource.Type.PAGE;
        String path = "/courses/" + courseId + (pages ? "/pages" : "/files");
        List<CourseResource> resources = new ArrayList<>();
        for (JsonNode item : getAll("/api/v1" + path + "?per_page=100", warnings)) {
            if (item.path("locked_for_user").asBoolean() || item.path("hidden_for_user").asBoolean()
                    || (pages && !item.path("published").asBoolean(true))) { continue; }
            String id = pages ? required(item, "url") : Long.toString(positiveId(item, "id"));
            if (!PageContent.isValidSlug(id)) { throw new DiscoveryException(INVALID_RESPONSE); }
            resources.add(new CourseResource(id, courseId, required(item, pages ? "title" : "display_name"), type,
                    source(path + "/" + id)));
        }
        return resources;
    }

    @Override
    public CourseNavigation.Listing listSection(long courseId, CourseNavigation.Section section)
            throws DiscoveryException {
        if (courseId <= 0) { throw new DiscoveryException(INVALID_INPUT); }
        List<String> warnings = new ArrayList<>();
        List<CourseNavigation.Entry> entries = new ArrayList<>();
        if (section == CourseNavigation.Section.MODULES) {
            for (JsonNode module : getAll("/api/v1/courses/" + courseId + "/modules?per_page=100", warnings)) {
                if (module.path("published").asBoolean(true)) {
                    entries.add(new CourseNavigation.Entry(required(module, "name"), positiveId(module, "id"), 0, null));
                }
            }
        } else {
            CourseResource.Type type = section == CourseNavigation.Section.PAGES
                    ? CourseResource.Type.PAGE : CourseResource.Type.FILE;
            for (CourseResource resource : readDirectory(courseId, type, warnings)) {
                entries.add(new CourseNavigation.Entry(resource.getTitle(), 0, 0,
                        origin.resolve(resource.getSourceUrl().getRawPath())));
            }
        }
        return new CourseNavigation.Listing(entries, warnings);
    }

    @Override
    public CourseNavigation.Listing listModuleItems(long courseId, long moduleId) throws DiscoveryException {
        if (courseId <= 0 || moduleId <= 0) { throw new DiscoveryException(INVALID_INPUT); }
        String course = "/courses/" + courseId;
        List<String> warnings = new ArrayList<>();
        List<CourseNavigation.Entry> entries = new ArrayList<>();
        for (JsonNode item : getAll("/api/v1" + course + "/modules/" + moduleId + "/items?per_page=100", warnings)) {
            if (!item.path("published").asBoolean(true)) { continue; }
            String type = required(item, "type");
            URI target = null;
            if (!"SubHeader".equals(type) && !item.path("locked_for_user").asBoolean()) {
                String path = course + "/modules/items/" + positiveId(item, "id");
                String slug = item.path("page_url").asText("");
                if ("Page".equals(type) && PageContent.isValidSlug(slug)) { path = course + "/pages/" + slug; }
                if ("File".equals(type) && item.path("content_id").asLong() > 0) {
                    path = course + "/files/" + item.path("content_id").asLong();
                }
                try {
                    target = new URI(origin.getScheme(), origin.getAuthority(), path, null, null);
                } catch (URISyntaxException exception) {
                    throw new DiscoveryException(INVALID_RESPONSE);
                }
            }
            entries.add(new CourseNavigation.Entry(required(item, "title"), 0,
                    Math.max(0, Math.min(20, item.path("indent").asInt())), target));
        }
        return new CourseNavigation.Listing(entries, warnings);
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
            AskPageException.Code code;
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
        if (courseId <= 0) { throw new DiscoveryException(INVALID_INPUT); }
        String path = "/courses/" + courseId;
        JsonNode item = getObject("/api/v1" + path);
        if (positiveId(item, "id") != courseId) { throw new DiscoveryException(INVALID_RESPONSE); }
        Course course = new Course(courseId, required(item, "name"), item.path("course_code").asText(""));
        String defaultView = item.path("default_view").asText("");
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
        return new Home(course, defaultView, origin.resolve(path), front, frontPageFailure);
    }

    @Override
    public PageContent readCoursePage(long courseId, String slug) throws DiscoveryException {
        if (courseId <= 0 || !PageContent.isValidSlug(slug)) { throw new DiscoveryException(INVALID_INPUT); }
        return readPageObject(courseId, getObject("/api/v1/courses/" + courseId + "/pages/" + slug), slug);
    }

    private PageContent readPageObject(long courseId, JsonNode page, String expectedSlug) throws DiscoveryException {
        if (page.path("locked_for_user").asBoolean() || !page.path("published").asBoolean(true)) {
            throw new DiscoveryException(PERMISSION_DENIED);
        }
        String slug = required(page, "url");
        if (!PageContent.isValidSlug(slug) || (expectedSlug != null && !expectedSlug.equals(slug))) {
            throw new DiscoveryException(INVALID_RESPONSE);
        }
        return new PageContent(courseId, slug, required(page, "title"), required(page, "body"),
                source("/courses/" + courseId + "/pages/" + slug));
    }

    private JsonNode getObject(String path) throws DiscoveryException {
        try {
            URI endpoint = new URI(origin.getScheme(), origin.getAuthority(), path, null, null);
            HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + token).header("Accept", "application/json").GET().build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status == 401 || status == 403) { throw new DiscoveryException(PERMISSION_DENIED); }
            if (status != 200) { throw new DiscoveryException(UNAVAILABLE); }
            JsonNode item = json.readTree(response.body());
            if (item == null || !item.isObject()) { throw new DiscoveryException(INVALID_RESPONSE); }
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

    private URI source(String path) throws DiscoveryException {
        try {
            // In production this is HTTPS. Local fixture origins use a synthetic HTTPS source.
            return new URI("https", null, origin.getHost(), -1, path, null, null);
        }
        catch (URISyntaxException exception) { throw new DiscoveryException(INVALID_RESPONSE); }
    }
    private List<JsonNode> getAll(String path, List<String> warnings) throws DiscoveryException {
        URI next = origin.resolve(path);
        String allowedPath = next.getPath();
        List<JsonNode> items = new ArrayList<>();
        Set<URI> visited = new HashSet<>();
        for (int page = 0; next != null && page < MAX_PAGES; page++) {
            if (!origin.getScheme().equals(next.getScheme()) || !origin.getAuthority().equals(next.getAuthority())
                    || !allowedPath.equals(next.getPath()) || next.getUserInfo() != null || next.getFragment() != null
                    || !visited.add(next)) { throw new DiscoveryException(INVALID_RESPONSE); }
            try {
                HttpRequest request = HttpRequest.newBuilder(next).timeout(Duration.ofSeconds(20))
                        .header("Authorization", "Bearer " + token).header("Accept", "application/json").GET().build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                int status = response.statusCode();
                if (status == 401 || status == 403) { throw new DiscoveryException(PERMISSION_DENIED); }
                if (status != 200) { throw new DiscoveryException(UNAVAILABLE); }
                JsonNode body;
                try { body = json.readTree(response.body()); }
                catch (IOException exception) { throw new DiscoveryException(INVALID_RESPONSE); }
                if (body == null || !body.isArray()) { throw new DiscoveryException(INVALID_RESPONSE); }
                body.forEach(items::add);
                Matcher matcher = NEXT.matcher(String.join(",", response.headers().allValues("Link")));
                next = matcher.find() ? origin.resolve(matcher.group(1)) : null;
            }
            catch (InterruptedException exception) {
                Thread.currentThread().interrupt(); throw new DiscoveryException(DISCONNECTED);
            }
            catch (IOException exception) { throw new DiscoveryException(DISCONNECTED); }
            catch (IllegalArgumentException exception) { throw new DiscoveryException(INVALID_RESPONSE); }
        }
        if (next != null) { warnings.add("Listing reached the 20-page limit. Results are incomplete."); }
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
}
