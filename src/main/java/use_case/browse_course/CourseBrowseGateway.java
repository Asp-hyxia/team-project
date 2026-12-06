package use_case.browse_course;

import java.net.URI;
import java.util.List;

import entity.Course;
import use_case.ask_page.PageContent;
import use_case.find_resources.DiscoveryException;

/** Provides authorized course navigation and Page reads. */
public interface CourseBrowseGateway {
    /**
     * Loads the course metadata and any available homepage.
     *
     * @param courseId Canvas course ID
     * @return course details and homepage loading result
     * @throws DiscoveryException if the requested Canvas data cannot be read
     */
    Home readHome(long courseId) throws DiscoveryException;

    /**
     * Reads one Page from the given course.
     *
     * @param courseId Canvas course ID
     * @param slug Canvas Page slug
     * @return the authorized Page content
     * @throws DiscoveryException if the requested Canvas data cannot be read
     */
    PageContent readCoursePage(long courseId, String slug) throws DiscoveryException;

    /**
     * Loads the entries in a course section.
     *
     * @param courseId Canvas course ID
     * @param section course directory section
     * @return directory entries and warnings
     * @throws DiscoveryException if the requested Canvas data cannot be read
     */
    CourseNavigation.Listing listSection(long courseId, CourseNavigation.Section section)
            throws DiscoveryException;

    /**
     * Loads the entries in a specific module.
     *
     * @param courseId Canvas course ID
     * @param moduleId Canvas module ID
     * @return module entries and warnings
     * @throws DiscoveryException if the requested Canvas data cannot be read
     */
    CourseNavigation.Listing listModuleItems(long courseId, long moduleId)
            throws DiscoveryException;

    /** Contains course metadata and the result of loading its homepage and navigation. */
    final class Home {
        private final Course course;
        private final String defaultView;
        private final URI source;
        private final PageContent frontPage;
        private final DiscoveryException.Code frontPageFailure;
        private final List<CourseNavigation.Tab> tabs;
        private final String navigationWarning;

        public Home(
                Course course,
                String defaultView,
                URI source,
                PageContent frontPage,
                DiscoveryException.Code frontPageFailure) {
            this(course, defaultView, source, frontPage, frontPageFailure, List.of(), "");
        }

        public Home(
                Course course,
                String defaultView,
                URI source,
                PageContent frontPage,
                DiscoveryException.Code frontPageFailure,
                List<CourseNavigation.Tab> tabs,
                String navigationWarning) {
            this.course = course;
            this.defaultView = defaultView;
            this.source = source;
            this.frontPage = frontPage;
            this.frontPageFailure = frontPageFailure;
            this.tabs = List.copyOf(tabs);
            this.navigationWarning = navigationWarning;
        }

        /**
         * Returns course metadata.
         *
         * @return course metadata
         */
        public Course course() {
            return course;
        }

        /**
         * Returns the Canvas default view.
         *
         * @return the Canvas default view
         */
        public String defaultView() {
            return defaultView;
        }

        /**
         * Returns the canonical course URL.
         *
         * @return the canonical course URL
         */
        public URI source() {
            return source;
        }

        /**
         * Returns the front Page, or null when unavailable.
         *
         * @return the front Page, or null when unavailable
         */
        public PageContent frontPage() {
            return frontPage;
        }

        /**
         * Returns the front Page failure code, or null.
         *
         * @return the front Page failure code, or null
         */
        public DiscoveryException.Code frontPageFailure() {
            return frontPageFailure;
        }

        /**
         * Returns the navigation tabs.
         *
         * @return the navigation tabs
         */
        public List<CourseNavigation.Tab> tabs() {
            return tabs;
        }

        /**
         * Returns the navigation warning, or an empty string.
         *
         * @return the navigation warning, or an empty string
         */
        public String navigationWarning() {
            return navigationWarning;
        }
    }
}
