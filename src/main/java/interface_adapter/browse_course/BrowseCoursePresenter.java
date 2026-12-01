package interface_adapter.browse_course;

import java.util.List;
import java.util.stream.Collectors;
import use_case.ask_page.PageContent;
import use_case.browse_course.CourseBrowseGateway;
import use_case.browse_course.CourseNavigation;
import use_case.find_resources.DiscoveryException;
import static interface_adapter.browse_course.BrowseCourseViewModel.State;

public final class BrowseCoursePresenter {
    private final BrowseCourseViewModel model;

    public BrowseCoursePresenter(BrowseCourseViewModel model) { this.model = model; }

    void catalogChanged(long courseId) {
        if (model.state().courseId == courseId) { model.catalogChanged(); }
    }

    void home(CourseBrowseGateway.Home home) {
        model.courseOpened("modules".equals(home.defaultView()),
                home.tabs().stream().map(tab -> new BrowseCourseViewModel.Tab(tab.title,
                        tab.section == null ? null : BrowseCourseViewModel.Section.valueOf(tab.section.name()),
                        tab.source)).collect(Collectors.toUnmodifiableList()), home.navigationWarning());
        PageContent page = home.frontPage();
        String status = home.frontPageFailure() == null ? "" : message(home.frontPageFailure());
        model.publish(new State(home.course().getId(), home.course().getName(), home.source(),
                page == null ? "" : page.text, page == null ? null : home.source().resolve(page.source.getRawPath()),
                status, false));
    }

    void page(PageContent page) {
        State current = model.state();
        model.publish(new State(current.courseId, current.courseName, current.source, page.text,
                current.source.resolve(page.source.getRawPath()), "", false));
    }

    void status(String status, boolean loading) {
        State current = model.state();
        model.publish(new State(current.courseId, current.courseName, current.source, current.html,
                current.pageSource, status, loading));
    }

    void failure(DiscoveryException exception) {
        status(message(exception.getCode()), false);
    }

    BrowseCourseViewModel.Directory directory(CourseNavigation.Listing listing) {
        return new BrowseCourseViewModel.Directory(listing.entries.stream()
                .map(entry -> new BrowseCourseViewModel.Row(entry.title, entry.moduleId, entry.indent, entry.source))
                .collect(Collectors.toUnmodifiableList()), listing.warnings, null);
    }

    BrowseCourseViewModel.Directory directoryFailure(DiscoveryException.Code code) {
        return new BrowseCourseViewModel.Directory(List.of(), List.of(), message(code));
    }

    private String message(DiscoveryException.Code code) {
        switch (code) {
            case INVALID_INPUT: return "Enter a course URL from the configured Canvas site.";
            case PERMISSION_DENIED: return "Canvas denied access. Check your token and course access.";
            case DISCONNECTED: return "Could not connect to Canvas. Try again.";
            case INVALID_RESPONSE: return "Canvas returned a course response that could not be read.";
            default: return "Canvas could not open this course or Page.";
        }
    }
}
