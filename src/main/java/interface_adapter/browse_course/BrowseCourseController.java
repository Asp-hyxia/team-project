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

    public List<String> recentCourses() { return input.recentCourses(); }

    public void discoverPageAttachments(long courseId, URI destination) {
        if (!input.canPreview(courseId, destination)) { return; }
        try {
            worker.execute(() -> {
                try {
                    input.follow(courseId, destination);
                    ui.execute(() -> presenter.catalogChanged(courseId));
                } catch (DiscoveryException ignored) {
                    // The browser can still open the original using its own Canvas session.
                }
            });
        } catch (RejectedExecutionException ignored) {
            // Opening in the browser does not depend on the catalog worker.
        }
    }

    public void discoverModuleAttachments(long courseId, long moduleId) {
        load(() -> {
            int scanned = 0;
            int unavailable = 0;
            var pages = new java.util.LinkedHashSet<URI>();
            for (var entry : input.listModuleItems(courseId, moduleId).entries) {
                if (entry.source != null && input.canPreview(courseId, entry.source)) { pages.add(entry.source); }
            }
            for (URI page : pages) {
                try {
                    input.follow(courseId, page);
                    scanned++;
                } catch (DiscoveryException failure) {
                    unavailable++;
                }
            }
            String summary = "Checked " + scanned + " module Pages for attachments."
                    + (unavailable > 0 ? " Canvas could not open " + unavailable + " Pages." : "");
            return () -> {
                presenter.status(summary, false);
                presenter.catalogChanged(courseId);
            };
        }, presenter::failure);
    }

    public boolean isModulesLink(long courseId, URI target) { return input.isModulesLink(courseId, target); }

    public boolean follow(long courseId, URI target, Runnable fallback) {
        if (!input.canPreview(courseId, target)) { return false; }
        load(() -> {
            var page = input.follow(courseId, target);
            return () -> presenter.page(page);
        }, failure -> {
            presenter.failure(failure);
            if (failure.getCode() != DiscoveryException.Code.DISCONNECTED) { fallback.run(); }
        });
        return true;
    }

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
