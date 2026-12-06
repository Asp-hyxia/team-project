package interface_adapter.browse_course;

import use_case.ask_page.PageContent;
import use_case.browse_course.BrowseCourseHome;
import use_case.browse_course.BrowseCourseInputBoundary.ModuleAttachmentScan;
import use_case.browse_course.CourseNavigation;
import use_case.find_resources.DiscoveryException;

/** Receives browsing results and translates directory data for the course workspace. */
public interface BrowseFeedback {
    /**
     * Signals that the catalog for the selected course should be refreshed.
     *
     * @param courseId Canvas course ID
     */
    void catalogChanged(long courseId);

    /**
     * Publishes a successfully opened course.
     *
     * @param home course metadata and homepage result
     */
    void home(BrowseCourseHome home);

    /**
     * Publishes attachment scan counts for the selected course.
     *
     * @param courseId Canvas course ID
     * @param scan counts of successful and unavailable Page reads
     */
    void moduleAttachments(long courseId, ModuleAttachmentScan scan);

    /**
     * Publishes the selected Page preview.
     *
     * @param page authorized Page content
     */
    void page(PageContent page);

    /**
     * Updates the current browsing message and busy state.
     *
     * @param status message shown in the workspace
     * @param loading whether work is in progress
     */
    void status(String status, boolean loading);

    /**
     * Reports a navigation failure.
     *
     * @param exception failure returned by the browsing use case
     */
    void failure(DiscoveryException exception);

    /**
     * Converts directory results into rows for the workspace.
     *
     * @param listing entries and warnings returned by the use case
     * @return directory rows ready for display
     */
    BrowseCourseDirectory.Directory directory(CourseNavigation.Listing listing);

    /**
     * Converts a directory failure into an empty result with a message.
     *
     * @param code reason the directory could not be loaded
     * @return an empty directory with an error message
     */
    BrowseCourseDirectory.Directory directoryFailure(DiscoveryException.Code code);
}
