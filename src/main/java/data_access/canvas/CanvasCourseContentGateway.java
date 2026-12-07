package data_access.canvas;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

import entity.CourseResource;
import use_case.ask_page.PageContent;
import use_case.browse_course.CanvasContentGateway;
import use_case.browse_course.CourseBrowseGateway;
import use_case.browse_course.CourseNavigation;
import use_case.find_resources.DiscoveryException;
import use_case.find_resources.ResourceListing;
import use_case.question_answering.CourseQuestionException;

/** Adapts Canvas browsing to the Page-based UC2 port. */
public final class CanvasCourseContentGateway implements CanvasContentGateway {
    private final CanvasResourceGateway canvas;

    public CanvasCourseContentGateway(CanvasResourceGateway canvas) {
        this.canvas = canvas;
    }

    @Override
    public ResourceListing listContent(long courseId) throws CourseQuestionException {
        try {
            final CourseBrowseGateway.Home home = canvas.readHome(courseId);
            final Map<String, CourseResource> catalog = new LinkedHashMap<>();
            final List<String> warnings = new ArrayList<>();
            if (home.frontPage() != null) {
                final PageContent page = home.frontPage();
                add(catalog, courseId, page.source, page.title, "Home");
            }
            else if (home.frontPageFailure() != null) {
                warnings.add("Home could not be read (" + home.frontPageFailure() + ").");
            }

            int availableSections = 0;
            DiscoveryException firstFailure = null;
            for (CourseNavigation.Section section : List.of(CourseNavigation.Section.PAGES,
                    CourseNavigation.Section.FILES, CourseNavigation.Section.MODULES)) {
                try {
                    final CourseNavigation.Listing listing = canvas.listSection(courseId, section);
                    availableSections++;
                    warnings.addAll(listing.warnings);
                    int modulePosition = 0;
                    for (CourseNavigation.Entry row : listing.entries) {
                        if (row.moduleId > 0) {
                            addModule(catalog, warnings, courseId, row, modulePosition++);
                        }
                        else {
                            add(catalog, courseId, row.source, row.title, section.name(), row.mediaType);
                        }
                    }
                }
                catch (DiscoveryException failure) {
                    if (firstFailure == null) {
                        firstFailure = failure;
                    }
                    final boolean listed = home.tabs().stream().anyMatch(tab -> tab.section == section);
                    if (listed || !home.navigationWarning().isEmpty()) {
                        warnings.add(section.name() + " could not be listed (" + failure.getCode() + ").");
                    }
                }
            }
            if (catalog.isEmpty() && availableSections == 0) {
                throw firstFailure;
            }
            if (home.frontPage() != null) {
                discoverLinks(catalog, home.frontPage(), "Home");
            }
            for (PageContent page : canvas.visitedPages(courseId)) {
                final CourseResource entry = catalog.get(page.slug);
                final List<String> moduleLocations = entry == null ? List.of() : entry.getLocations().stream()
                        .filter(location -> location.startsWith("Modules / ")).collect(java.util.stream.Collectors.toList());
                for (String location : moduleLocations.isEmpty() ? List.of("Page") : moduleLocations) {
                    discoverLinks(catalog, page, location + " / " + page.title);
                }
            }
            for (Map.Entry<String, CourseResource> entry : catalog.entrySet()) {
                final CourseResource resource = entry.getValue();
                if (resource.getType() == CourseResource.Type.FILE && resource.getMediaType().isBlank()
                        && !resource.getTitle().toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")) {
                    try {
                        final var file = canvas.readFileMetadata(courseId, Long.parseLong(resource.getId().substring(5)));
                        entry.setValue(new CourseResource(resource.getId(), courseId, resource.getTitle(),
                                resource.getType(), resource.getSourceUrl(), resource.getLocations(),
                                file.path("content-type").asText("")));
                    }
                    catch (DiscoveryException | NumberFormatException ignored) {
                        // Keep the catalog entry when Canvas does not expose its file metadata.
                    }
                }
            }
            return new ResourceListing(new ArrayList<>(catalog.values()), warnings);
        }
        catch (DiscoveryException failure) {
            throw translate(failure);
        }
    }

    @Override
    public ResourceListing listContent(long courseId, String parentId) throws CourseQuestionException {
        if (parentId == null) {
            return listContent(courseId);
        }
        try {
            canvas.verifyCourseAccess(courseId);
            final Map<String, CourseResource> entries = new LinkedHashMap<>();
            if ("home".equals(parentId)) {
                final var home = canvas.readHome(courseId);
                if (home.frontPageFailure() != null) {
                    throw new DiscoveryException(home.frontPageFailure());
                }
                if (home.frontPage() != null) {
                    discoverLinks(entries, home.frontPage(), "Home");
                }
                return new ResourceListing(new ArrayList<>(entries.values()), List.of());
            }
            final CourseNavigation.Listing listing;
            if (parentId.matches("module/[1-9][0-9]*")) {
                listing = canvas.listModuleItems(courseId, Long.parseLong(parentId.substring(7)));
            }
            else {
                listing = canvas.listSection(courseId, CourseNavigation.Section.valueOf(
                        parentId.toUpperCase(java.util.Locale.ROOT)));
            }
            for (CourseNavigation.Entry row : listing.entries) {
                if (row.moduleId > 0) {
                    final String id = "module/" + row.moduleId;
                    entries.put(id, new CourseResource(id, courseId, row.title, CourseResource.Type.MODULE_ITEM,
                            canvas.source("/courses/" + courseId + "/modules/" + row.moduleId)));
                }
                else if (row.source != null) {
                    add(entries, courseId, row.source, row.title, parentId, row.mediaType);
                }
            }
            return new ResourceListing(new ArrayList<>(entries.values()), listing.warnings);
        }
        catch (IllegalArgumentException failure) {
            throw new CourseQuestionException(CourseQuestionException.Code.INVALID_INPUT);
        }
        catch (DiscoveryException failure) {
            throw translate(failure);
        }
    }

    private void discoverLinks(Map<String, CourseResource> catalog, PageContent page, String location)
            throws DiscoveryException {
        for (Element link : Jsoup.parseBodyFragment(page.text).select("a[href], a[data-api-endpoint]")) {
            URI target = catalogLink(page, link.attr("data-api-endpoint"));
            if (target == null) {
                target = catalogLink(page, link.attr("href"));
            }
            if (target == null) {
                continue;
            }
            String title = link.text().strip();
            if (title.isEmpty()) {
                title = target.getPath().substring(target.getPath().lastIndexOf('/') + 1);
            }
            add(catalog, page.courseId, target, title, location);
        }
    }

    private URI catalogLink(PageContent page, String address) throws DiscoveryException {
        if (address.isBlank()) {
            return null;
        }
        final URI target = canvas.resolveCourseLink(page, address);
        if (target == null || target.getPath() == null) {
            return null;
        }
        String path = target.getPath();
        if (path.startsWith("/api/v1/")) {
            path = path.substring("/api/v1".length());
        }
        final String prefix = "/courses/" + page.courseId + "/";
        final String item;
        if (path.startsWith(prefix)) {
            item = path.substring(prefix.length());
        }
        else if (path.startsWith("/files/")) {
            item = path.substring(1);
        }
        else {
            return null;
        }
        if (item.startsWith("pages/") && PageContent.isValidSlug(item.substring("pages/".length()))) {
            return canvas.source(path);
        }
        if (item.matches("files/[1-9][0-9]*/?(?:download|preview)?/?")) {
            return canvas.source(prefix + "files/" + item.substring("files/".length()).split("/")[0]);
        }
        if (("files".equals(item) || "files/".equals(item)) && target.getRawQuery() != null) {
            for (String parameter : target.getRawQuery().split("&")) {
                if (parameter.matches("preview=[1-9][0-9]*")) {
                    return canvas.source(prefix + "files/" + parameter.substring("preview=".length()));
                }
            }
        }
        return null;
    }

    private void addModule(Map<String, CourseResource> catalog, List<String> warnings, long courseId,
                           CourseNavigation.Entry module, int position) {
        try {
            final CourseNavigation.Listing items = canvas.listModuleItems(courseId, module.moduleId);
            warnings.addAll(items.warnings);
            for (CourseNavigation.Entry item : items.entries) {
                if (item.source != null) {
                    add(catalog, courseId, item.source, item.title,
                            "Modules / " + module.title + " #" + module.moduleId + " @" + position);
                }
            }
        }
        catch (DiscoveryException failure) {
            warnings.add("Module " + module.title + " could not be listed (" + failure.getCode() + ").");
        }
    }

    private void add(Map<String, CourseResource> catalog, long courseId, URI target, String title, String location)
            throws DiscoveryException {
        add(catalog, courseId, target, title, location, "");
    }

    private void add(Map<String, CourseResource> catalog, long courseId, URI target, String title, String location,
                     String mediaType) throws DiscoveryException {
        final String path = target.getPath().substring(("/courses/" + courseId + "/").length());
        final CourseResource.Type type;
        final String id;
        if (path.startsWith("pages/")) {
            type = CourseResource.Type.PAGE;
            id = path.substring("pages/".length());
        }
        else if (path.startsWith("files/")) {
            type = CourseResource.Type.FILE;
            id = "file/" + path.substring("files/".length());
        }
        else {
            type = CourseResource.Type.MODULE_ITEM;
            id = path;
        }
        final CourseResource old = catalog.get(id);
        final LinkedHashSet<String> locations = new LinkedHashSet<>();
        if (old != null) {
            locations.addAll(old.getLocations());
        }
        locations.add(location);
        catalog.put(id, new CourseResource(id, courseId, old == null ? title : old.getTitle(), type,
                canvas.source(target.getPath()), List.copyOf(locations),
                old != null && mediaType.isBlank() ? old.getMediaType() : mediaType));
    }

    @Override
    public Page readContent(long courseId, String contentId) throws CourseQuestionException {
        if (courseId <= 0 || !PageContent.isValidSlug(contentId) || contentId.contains("%")) {
            throw new CourseQuestionException(CourseQuestionException.Code.INVALID_INPUT);
        }
        try {
            canvas.verifyCourseAccess(courseId);
            final PageContent page = canvas.readCoursePage(courseId, contentId);
            return new Page(new CourseResource(page.slug, page.courseId, page.title, CourseResource.Type.PAGE,
                    page.source), page.text);
        }
        catch (DiscoveryException failure) {
            throw translate(failure);
        }
    }

    @Override
    public Pdf readPdf(long courseId, String id) throws CourseQuestionException {
        if (courseId <= 0 || id == null || !id.matches("file/[1-9][0-9]*")) {
            throw new CourseQuestionException(CourseQuestionException.Code.INVALID_INPUT);
        }
        try {
            canvas.verifyCourseAccess(courseId);
            return loadPdf(courseId, id);
        }
        catch (DiscoveryException failure) {
            throw translate(failure);
        }
    }

    private Pdf loadPdf(long courseId, String id) throws DiscoveryException {
        final long fileId;
        try {
            fileId = Long.parseLong(id.substring("file/".length()));
        }
        catch (NumberFormatException exception) {
            throw new DiscoveryException(DiscoveryException.Code.INVALID_INPUT);
        }
        final var file = canvas.readFileMetadata(courseId, fileId);
        final byte[] bytes = canvas.downloadPdf(file);
        final String title = file.path("display_name").asText("");
        if (title.isBlank()) {
            throw new DiscoveryException(DiscoveryException.Code.INVALID_RESPONSE);
        }
        try (var document = Loader.loadPDF(bytes)) {
            final String text = document.getCurrentAccessPermission().canExtractContent()
                    ? new PDFTextStripper().getText(document).strip() : "";
            return new Pdf(new CourseResource(id, courseId, title, CourseResource.Type.FILE,
                    canvas.source("/courses/" + courseId + "/files/" + fileId), List.of(), "application/pdf"),
                    text, bytes);
        }
        catch (IOException exception) {
            throw new DiscoveryException(DiscoveryException.Code.INVALID_RESPONSE);
        }
    }

    private static CourseQuestionException translate(DiscoveryException failure) {
        final CourseQuestionException.Code code;
        switch (failure.getCode()) {
            case INVALID_INPUT: code = CourseQuestionException.Code.INVALID_INPUT; break;
            case PERMISSION_DENIED: code = CourseQuestionException.Code.PERMISSION_DENIED; break;
            case INVALID_RESPONSE: code = CourseQuestionException.Code.INVALID_RESPONSE; break;
            default: code = CourseQuestionException.Code.CONTENT_UNAVAILABLE;
        }
        return new CourseQuestionException(code);
    }
}
