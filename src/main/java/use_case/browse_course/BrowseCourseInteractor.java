package use_case.browse_course;

import java.net.URI;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import use_case.ask_page.PageContent;
import use_case.find_resources.DiscoveryException;

public final class BrowseCourseInteractor implements BrowseCourseInputBoundary {
    private static final Pattern COURSE = Pattern.compile("/courses/([1-9][0-9]*)/?");
    private final CourseBrowseGateway gateway;
    private final URI origin;
    private final RecentCourses recent;

    public BrowseCourseInteractor(CourseBrowseGateway gateway, URI origin) {
        this(gateway, origin, new RecentCourses() {
            @Override public List<String> list() { return List.of(); }
            @Override public void remember(URI course) { }
        });
    }

    public BrowseCourseInteractor(CourseBrowseGateway gateway, URI origin, RecentCourses recent) {
        this.gateway = gateway;
        this.origin = origin;
        this.recent = recent;
    }

    @Override
    public CourseBrowseGateway.Home open(String address) throws DiscoveryException {
        try {
            URI url = URI.create(address.strip());
            Matcher course = COURSE.matcher(url.getRawPath() == null ? "" : url.getRawPath());
            if (sameOrigin(url) && course.matches()) {
                CourseBrowseGateway.Home home = gateway.readHome(Long.parseLong(course.group(1)));
                recent.remember(home.source());
                return home;
            }
        }
        catch (IllegalArgumentException exception) {
            throw invalidLink();
        }
        throw invalidLink();
    }

    @Override
    public PageContent follow(long courseId, URI destination) throws DiscoveryException {
        String prefix = "/courses/" + courseId + "/pages/";
        if (canPreview(courseId, destination)) {
            return gateway.readCoursePage(courseId, destination.getPath().substring(prefix.length()));
        }
        throw invalidLink();
    }

    @Override
    public boolean canPreview(long courseId, URI destination) {
        String prefix = "/courses/" + courseId + "/pages/";
        String path = destination.getPath();
        return sameOrigin(destination) && path != null && path.startsWith(prefix)
                && PageContent.isValidSlug(path.substring(prefix.length()))
                && !path.substring(prefix.length()).contains("%");
    }

    @Override
    public boolean isModulesLink(long courseId, URI destination) {
        String route = "/courses/" + courseId + "/modules";
        return sameOrigin(destination) && (route.equals(destination.getPath())
                || (route + "/").equals(destination.getPath()));
    }

    @Override
    public List<String> recentCourses() { return recent.list(); }

    private boolean sameOrigin(URI url) {
        return url.getUserInfo() == null && origin.getScheme().equalsIgnoreCase(url.getScheme())
                && origin.getHost().equalsIgnoreCase(url.getHost()) && port(origin) == port(url);
    }

    @Override
    public CourseNavigation.Listing listSection(long courseId, CourseNavigation.Section section)
            throws DiscoveryException {
        return gateway.listSection(courseId, section);
    }

    @Override
    public CourseNavigation.Listing listModuleItems(long courseId, long moduleId) throws DiscoveryException {
        return gateway.listModuleItems(courseId, moduleId);
    }

    private static int port(URI url) {
        return url.getPort() != -1 ? url.getPort() : "https".equalsIgnoreCase(url.getScheme()) ? 443 : 80;
    }

    private static DiscoveryException invalidLink() {
        return new DiscoveryException(DiscoveryException.Code.INVALID_INPUT);
    }
}
