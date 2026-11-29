package interface_adapter.browse_course;

import java.net.URI;
import java.util.concurrent.Executor;
import use_case.browse_course.BrowseCourseInputBoundary;
import use_case.find_resources.DiscoveryException;

public final class BrowseCourseController {
    @FunctionalInterface
    private interface Request {
        Runnable load() throws DiscoveryException;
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
        });
    }

    public boolean follow(long courseId, URI destination) {
        if (!input.canPreview(courseId, destination)) {
            return false;
        }
        load(() -> {
            var page = input.follow(courseId, destination);
            return () -> presenter.page(page);
        });
        return true;
    }

    private void load(Request request) {
        presenter.status("Loading from Canvas…", true);
        try {
            worker.execute(() -> {
                try {
                    ui.execute(request.load());
                } catch (DiscoveryException exception) {
                    ui.execute(() -> presenter.failure(exception));
                } catch (RuntimeException exception) {
                    ui.execute(() -> presenter.status("Could not load from Canvas. Try again.", false));
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException exception) {
            presenter.status("Canvas browsing is unavailable. Try again.", false);
        }
    }
}
