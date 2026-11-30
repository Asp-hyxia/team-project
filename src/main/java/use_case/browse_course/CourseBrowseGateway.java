package use_case.browse_course;

import entity.Course;
import java.net.URI;
import java.util.List;
import use_case.ask_page.PageContent;
import use_case.find_resources.DiscoveryException;

public interface CourseBrowseGateway {
    Home readHome(long courseId) throws DiscoveryException;
    PageContent readCoursePage(long courseId, String slug) throws DiscoveryException;
    CourseNavigation.Listing listSection(long courseId, CourseNavigation.Section section) throws DiscoveryException;
    CourseNavigation.Listing listModuleItems(long courseId, long moduleId) throws DiscoveryException;

    final class Home {
        private final Course course;
        private final String defaultView;
        private final URI source;
        private final PageContent frontPage;
        private final DiscoveryException.Code frontPageFailure;
        private final List<CourseNavigation.Tab> tabs;
        private final String navigationWarning;

        public Home(Course course, String defaultView, URI source, PageContent frontPage,
                    DiscoveryException.Code frontPageFailure) {
            this(course, defaultView, source, frontPage, frontPageFailure, List.of(), "");
        }

        public Home(Course course, String defaultView, URI source, PageContent frontPage,
                    DiscoveryException.Code frontPageFailure, List<CourseNavigation.Tab> tabs,
                    String navigationWarning) {
            this.course = course;
            this.defaultView = defaultView;
            this.source = source;
            this.frontPage = frontPage;
            this.frontPageFailure = frontPageFailure;
            this.tabs = List.copyOf(tabs);
            this.navigationWarning = navigationWarning;
        }

        public Course course() { return course; }
        public String defaultView() { return defaultView; }
        public URI source() { return source; }
        public PageContent frontPage() { return frontPage; }
        public DiscoveryException.Code frontPageFailure() { return frontPageFailure; }
        public List<CourseNavigation.Tab> tabs() { return tabs; }
        public String navigationWarning() { return navigationWarning; }
    }
}
