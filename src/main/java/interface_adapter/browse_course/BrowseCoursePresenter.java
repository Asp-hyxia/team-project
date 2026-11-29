package interface_adapter.browse_course;

import java.net.URI;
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

    void home(CourseBrowseGateway.Home home) {
        model.courseOpened("modules".equals(home.defaultView()));
        PageContent page = home.frontPage();
        long id = home.course().getId();
        String name = home.course().getName();
        if (page != null) {
            showPage(id, name, home.source(), page);
        } else {
            String status = "Open the course in Canvas to see its home.";
            if ("modules".equals(home.defaultView())) {
                status = "Expand a module to see its items.";
            } else if (home.frontPageFailure() != null) {
                status = message(home.frontPageFailure());
            }
            model.publish(new State(id, name, name, "", home.source(), status, false));
        }
    }

    void page(PageContent page) {
        State current = model.state();
        showPage(current.courseId, current.courseName, current.source, page);
    }

    private void showPage(long id, String name, URI source, PageContent page) {
        model.publish(new State(id, name, page.title, page.text,
                source.resolve(page.source.getRawPath()), "", false));
    }

    void status(String status, boolean loading) {
        if (loading) { model.setFailedPage(null); }
        State current = model.state();
        model.publish(new State(current.courseId, current.courseName, current.title, current.html,
                current.source, status, loading));
    }

    void failure(DiscoveryException exception) {
        status(message(exception.getCode()), false);
    }

    void pageFailure(URI page, DiscoveryException exception) {
        model.setFailedPage(page);
        failure(exception);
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
            case INVALID_RESPONSE: return "Canvas returned content that could not be previewed.";
            default: return "Canvas could not open this course or Page.";
        }
    }
}
