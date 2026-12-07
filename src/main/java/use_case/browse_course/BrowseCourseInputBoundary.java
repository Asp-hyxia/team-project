package use_case.browse_course;

import java.net.URI;
import java.util.List;

import use_case.ask_page.PageContent;
import use_case.find_resources.DiscoveryException;

/** Defines the operations available to the course browsing controller. */
public interface BrowseCourseInputBoundary {
    /**
     * Opens a course at the given Canvas address.
     *
     * @param address Canvas course URL
     * @return course information for the browser
     * @throws DiscoveryException if the requested Canvas data cannot be read
     */
    BrowseCourseHome open(String address) throws DiscoveryException;

    /**
     * Opens a course selected from the Canvas course list.
     *
     * @param courseId Canvas course ID
     * @return course information for the browser
     * @throws DiscoveryException if the requested Canvas data cannot be read
     */
    BrowseCourseHome open(long courseId) throws DiscoveryException;

    /**
     * Reads the destination Page within the selected course.
     *
     * @param courseId Canvas course ID
     * @param destination Canvas link to inspect
     * @return the authorized Page content
     * @throws DiscoveryException if the requested Canvas data cannot be read
     */
    PageContent follow(long courseId, URI destination) throws DiscoveryException;

    /**
     * Checks whether the destination can be previewed within the selected course.
     *
     * @param courseId Canvas course ID
     * @param destination Canvas link to inspect
     * @return whether the link is a supported Page in the selected course
     */
    boolean canPreview(long courseId, URI destination);

    /**
     * Checks whether the destination is the native Modules page.
     *
     * @param courseId Canvas course ID
     * @param destination Canvas link to inspect
     * @return whether the link is the native Modules page
     */
    boolean isModulesLink(long courseId, URI destination);

    /**
     * Returns the recently opened course URLs.
     *
     * @return recently opened course URLs
     */
    List<String> recentCourses();

    /**
     * Lists the available entries in a course section.
     *
     * @param courseId Canvas course ID
     * @param section course directory section
     * @return directory entries and warnings
     * @throws DiscoveryException if the requested Canvas data cannot be read
     */
    CourseNavigation.Listing listSection(long courseId, CourseNavigation.Section section)
            throws DiscoveryException;

    /**
     * Lists the entries in the selected module.
     *
     * @param courseId Canvas course ID
     * @param moduleId Canvas module ID
     * @return module entries and warnings
     * @throws DiscoveryException if the requested Canvas data cannot be read
     */
    CourseNavigation.Listing listModuleItems(long courseId, long moduleId)
            throws DiscoveryException;

    /**
     * Checks eligible module Pages for attachments and returns the scan counts.
     *
     * @param courseId Canvas course ID
     * @param moduleId Canvas module ID
     * @return counts of accessible and inaccessible Pages
     * @throws DiscoveryException if the requested Canvas data cannot be read
     */
    ModuleAttachmentScan scanModuleAttachments(long courseId, long moduleId)
            throws DiscoveryException;

    /** Counts the accessible and unavailable Pages checked during a module scan. */
    final class ModuleAttachmentScan {
        public final int scanned;
        public final int unavailable;

        ModuleAttachmentScan(int scanned, int unavailable) {
            this.scanned = scanned;
            this.unavailable = unavailable;
        }
    }
}
