package interface_adapter.browse_course;


import java.util.List;
import java.util.stream.Collectors;

import interface_adapter.browse_course.BrowseCourseViewModel.State;
import use_case.ask_page.PageContent;
import use_case.browse_course.BrowseCourseHome;
import use_case.browse_course.BrowseCourseInputBoundary.ModuleAttachmentScan;
import use_case.browse_course.CourseNavigation;
import use_case.find_resources.DiscoveryException;

/** Converts browsing results and failures into Swing view state. */
public final class BrowseCoursePresenter implements BrowseFeedback {
    private final BrowseCourseViewModel model;

    /**
     * Creates a presenter backed by the given view model.
     *
     * @param model workspace state updated by the presenter
     */
    public BrowseCoursePresenter(BrowseCourseViewModel model) {
        this.model = model;
    }

    @Override
    public void catalogChanged(long courseId) {
        if (model.state().courseId == courseId) {
            model.catalogChanged();
        }
    }

    @Override
    public void home(BrowseCourseHome home) {
        model.courseOpened(
                "modules".equals(home.defaultView),
                home.tabs.stream()
                        .map(
                                tab ->
                                        new BrowseCourseDirectory.Tab(
                                                tab.title,
                                                tab.section == null
                                                        ? null
                                                        : BrowseCourseDirectory.Section.valueOf(
                                                                tab.section.name()),
                                                tab.source))
                        .collect(Collectors.toUnmodifiableList()),
                home.navigationWarning);
        final PageContent page = home.frontPage;
        final String status = home.frontPageFailure == null ? "" : message(home.frontPageFailure);
        model.publish(
                new State(
                        home.courseId,
                        home.courseName,
                        home.source,
                        page == null ? "" : page.text,
                        page == null ? null : home.source.resolve(page.source.getRawPath()),
                        status,
                        false));
    }

    @Override
    public void moduleAttachments(long courseId, ModuleAttachmentScan scan) {
        final String summary =
                "Checked "
                        + scan.scanned
                        + " module Pages for attachments."
                        + (scan.unavailable > 0
                                ? " Canvas could not open " + scan.unavailable + " Pages."
                                : "");
        status(summary, false);
        catalogChanged(courseId);
    }

    @Override
    public void page(PageContent page) {
        final State current = model.state();
        model.publish(
                new State(
                        current.courseId,
                        current.courseName,
                        current.source,
                        page.text,
                        current.source.resolve(page.source.getRawPath()),
                        "",
                        false));
    }

    @Override
    public void status(String status, boolean loading) {
        final State current = model.state();
        model.publish(
                new State(
                        current.courseId,
                        current.courseName,
                        current.source,
                        current.html,
                        current.pageSource,
                        status,
                        loading));
    }

    @Override
    public void failure(DiscoveryException exception) {
        status(message(exception.getCode()), false);
    }

    @Override
    public BrowseCourseDirectory.Directory directory(CourseNavigation.Listing listing) {
        return new BrowseCourseDirectory.Directory(
                listing.entries.stream()
                        .map(
                                entry ->
                                        new BrowseCourseDirectory.Row(
                                                entry.title,
                                                entry.moduleId,
                                                entry.indent,
                                                entry.source))
                        .collect(Collectors.toUnmodifiableList()),
                listing.warnings,
                null);
    }

    @Override
    public BrowseCourseDirectory.Directory directoryFailure(DiscoveryException.Code code) {
        return new BrowseCourseDirectory.Directory(List.of(), List.of(), message(code));
    }

    private String message(DiscoveryException.Code code) {
        switch (code) {
            case INVALID_INPUT:
                return "Enter a course URL from the configured Canvas site.";
            case PERMISSION_DENIED:
                return "Canvas denied access. Check your token and course access.";
            case DISCONNECTED:
                return "Could not connect to Canvas. Try again.";
            case INVALID_RESPONSE:
                return "Canvas returned a course response that could not be read.";
            default:
                return "Canvas could not open this course or Page.";
        }
    }
}
