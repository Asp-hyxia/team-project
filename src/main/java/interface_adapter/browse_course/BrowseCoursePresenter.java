package interface_adapter.browse_course;

import java.net.URI;
import use_case.ask_page.PageContent;
import use_case.browse_course.CourseBrowseGateway;
import use_case.find_resources.DiscoveryException;
import static interface_adapter.browse_course.BrowseCourseViewModel.State;

public final class BrowseCoursePresenter {
    private final BrowseCourseViewModel model;

    public BrowseCoursePresenter(BrowseCourseViewModel model) { this.model = model; }

    void home(CourseBrowseGateway.Home home) {
        PageContent page = home.frontPage();
        long id = home.course().getId();
        String name = home.course().getName();
        if (page != null) {
            showPage(id, name, home.source(), page);
        } else {
            String status = "Open the course in Canvas to see its home.";
            if ("modules".equals(home.defaultView())) {
                status = "This course uses Modules. Open Canvas to browse them.";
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
        State current = model.state();
        model.publish(new State(current.courseId, current.courseName, current.title, current.html,
                current.source, status, loading));
    }

    void failure(DiscoveryException exception) {
        status(message(exception.getCode()), false);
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
