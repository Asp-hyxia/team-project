package use_case.browse_course;

import java.net.URI;
import java.util.List;

import use_case.ask_page.PageContent;
import use_case.find_resources.DiscoveryException;

/** Course information needed to present the browsing workspace. */
public final class BrowseCourseHome {
    public final long courseId;
    public final String courseName;
    public final String defaultView;
    public final URI source;
    public final PageContent frontPage;
    public final DiscoveryException.Code frontPageFailure;
    public final List<CourseNavigation.Tab> tabs;
    public final String navigationWarning;

    BrowseCourseHome(CourseBrowseGateway.Home home) {
        courseId = home.course().getId();
        courseName = home.course().getName();
        defaultView = home.defaultView();
        source = home.source();
        frontPage = home.frontPage();
        frontPageFailure = home.frontPageFailure();
        tabs = home.tabs();
        navigationWarning = home.navigationWarning();
    }
}
