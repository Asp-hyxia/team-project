package interface_adapter.browse_course;

import java.net.URI;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import use_case.browse_course.BrowseCourseInputBoundary;
import use_case.browse_course.CourseNavigation;
import use_case.find_resources.DiscoveryException;

public final class BrowseCourseController {
    @FunctionalInterface
    private interface Request {
        Runnable load() throws DiscoveryException;
    }

    @FunctionalInterface
    private interface DirectoryRequest {
        CourseNavigation.Listing load() throws DiscoveryException;
    }

    private final BrowseCourseInputBoundary input;
    private final BrowseCoursePresenter presenter;
    private final Executor worker;
    private final Executor ui;

    public BrowseCourseController(BrowseCourseInputBoundary input, BrowseCoursePresenter presenter,
                                  Executor worker, Executor ui) {
        this.input = input;
        this.presenter = presenter;
        this.worker = worker;
        this.ui = ui;
    }

    public void open(String address) {
        load(() -> {
            var home = input.open(address);
            return () -> presenter.home(home);
        }, presenter::failure);
    }

    public boolean follow(long courseId, URI destination) {
        if (!input.canPreview(courseId, destination)) {
            return false;
        }
        load(() -> {
            var page = input.follow(courseId, destination);
            return () -> presenter.page(page);
        }, error -> presenter.pageFailure(destination, error));
        return true;
    }

    public boolean isModulesLink(long courseId, URI link) { return input.isModulesLink(courseId, link); }

    public List<String> recentCourses() { return input.recentCourses(); }

    public void listSection(long courseId, BrowseCourseViewModel.Section section,
                            Consumer<BrowseCourseViewModel.Directory> complete) {
        list(() -> input.listSection(courseId, CourseNavigation.Section.valueOf(section.name())), complete);
    }

    public void listModuleItems(long courseId, long moduleId, Consumer<BrowseCourseViewModel.Directory> complete) {
        list(() -> input.listModuleItems(courseId, moduleId), complete);
    }

    private void list(DirectoryRequest request, Consumer<BrowseCourseViewModel.Directory> complete) {
        try {
            worker.execute(() -> {
                BrowseCourseViewModel.Directory result;
                try {
                    result = presenter.directory(request.load());
                } catch (DiscoveryException exception) {
                    result = presenter.directoryFailure(exception.getCode());
                } catch (RuntimeException exception) {
                    result = presenter.directoryFailure(DiscoveryException.Code.UNAVAILABLE);
                }
                BrowseCourseViewModel.Directory loaded = result;
                ui.execute(() -> complete.accept(loaded));
            });
        } catch (RejectedExecutionException exception) {
            complete.accept(presenter.directoryFailure(DiscoveryException.Code.UNAVAILABLE));
        }
    }

    private void load(Request request, Consumer<DiscoveryException> failure) {
        presenter.status("Loading from Canvas…", true);
        try {
            worker.execute(() -> {
                try {
                    ui.execute(request.load());
                } catch (DiscoveryException exception) {
                    ui.execute(() -> failure.accept(exception));
                } catch (RuntimeException exception) {
                    ui.execute(() -> presenter.status("Could not load from Canvas. Try again.", false));
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException exception) {
            presenter.status("Canvas browsing is unavailable. Try again.", false);
        }
    }
}
