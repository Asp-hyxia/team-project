package interface_adapter.browse_course;

import java.net.URI;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

import use_case.browse_course.BrowseCourseInputBoundary;
import use_case.browse_course.CourseNavigation;
import use_case.find_resources.DiscoveryException;

/** Dispatches course browsing requests and publishes responses on the UI executor. */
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
    private final BrowseFeedback feedback;
    private final Executor worker;
    private final Executor ui;

    /**
     * Creates a controller for the browsing use case and its feedback.
     *
     * @param input course browsing input boundary
     * @param feedback receiver for browsing results
     * @param worker executor for background requests
     * @param ui executor for UI updates
     */
    public BrowseCourseController(
            BrowseCourseInputBoundary input,
            BrowseFeedback feedback,
            Executor worker,
            Executor ui) {
        this.input = input;
        this.feedback = feedback;
        this.worker = worker;
        this.ui = ui;
    }

    /**
     * Opens the course at the given Canvas address.
     *
     * @param address Canvas course URL
     */
    public void open(String address) {
        load(
                () -> {
                    final var home = input.open(address);
                    return () -> feedback.home(home);
                },
                feedback::failure);
    }

    /**
     * Opens a course selected from the Canvas favorites.
     *
     * @param courseId Canvas course ID
     */
    public void open(long courseId) {
        load(
                () -> {
                    final var home = input.open(courseId);
                    return () -> feedback.home(home);
                },
                feedback::failure);
    }

    /**
     * Returns recently opened course URLs.
     *
     * @return recently opened course URLs
     */
    public List<String> recentCourses() {
        return input.recentCourses();
    }

    /**
     * Discovers attachments on a browsable Canvas Page.
     *
     * @param courseId Canvas course ID
     * @param destination Canvas link to inspect
     */
    public void discoverPageAttachments(long courseId, URI destination) {
        if (!input.canPreview(courseId, destination)) {
            return;
        }
        try {
            worker.execute(
                    () -> {
                        try {
                            input.follow(courseId, destination);
                            ui.execute(() -> feedback.catalogChanged(courseId));
                        }
                        catch (DiscoveryException ignored) {
                            // The browser can still open the original using its own Canvas session.
                        }
                    });
        }
        catch (RejectedExecutionException ignored) {
            // Opening in the browser does not depend on the catalog worker.
        }
    }

    /**
     * Scans the selected module for linked Page attachments.
     *
     * @param courseId Canvas course ID
     * @param moduleId Canvas module ID
     */
    public void discoverModuleAttachments(long courseId, long moduleId) {
        load(
                () -> {
                    final var scan = input.scanModuleAttachments(courseId, moduleId);
                    return () -> feedback.moduleAttachments(courseId, scan);
                },
                feedback::failure);
    }

    /**
     * Checks whether a target opens the native Modules directory.
     *
     * @param courseId Canvas course ID
     * @param target Canvas link to inspect
     * @return whether the link is the native Modules page
     */
    public boolean isModulesLink(long courseId, URI target) {
        return input.isModulesLink(courseId, target);
    }

    /**
     * Attempts to preview a Page and invokes the fallback if Canvas cannot provide it.
     *
     * @param courseId Canvas course ID
     * @param target Canvas link to inspect
     * @param fallback action that opens the original link
     * @return whether a Page preview was scheduled
     */
    public boolean follow(long courseId, URI target, Runnable fallback) {
        if (!input.canPreview(courseId, target)) {
            return false;
        }
        load(
                () -> {
                    final var page = input.follow(courseId, target);
                    return () -> feedback.page(page);
                },
                failure -> {
                    feedback.failure(failure);
                    if (failure.getCode() != DiscoveryException.Code.DISCONNECTED) {
                        fallback.run();
                    }
                });
        return true;
    }

    /**
     * Loads the requested course section and reports its directory rows.
     *
     * @param courseId Canvas course ID
     * @param section course directory section
     * @param complete directory completion callback
     */
    public void listSection(
            long courseId,
            BrowseCourseDirectory.Section section,
            Consumer<BrowseCourseDirectory.Directory> complete) {
        list(
                () -> input.listSection(courseId, CourseNavigation.Section.valueOf(section.name())),
                complete);
    }

    /**
     * Loads the selected module and reports its directory rows.
     *
     * @param courseId Canvas course ID
     * @param moduleId Canvas module ID
     * @param complete directory completion callback
     */
    public void listModuleItems(
            long courseId, long moduleId, Consumer<BrowseCourseDirectory.Directory> complete) {
        list(() -> input.listModuleItems(courseId, moduleId), complete);
    }

    private void list(
            DirectoryRequest request, Consumer<BrowseCourseDirectory.Directory> complete) {
        try {
            worker.execute(
                    () -> {
                        BrowseCourseDirectory.Directory result;
                        try {
                            result = feedback.directory(request.load());
                        }
                        catch (DiscoveryException exception) {
                            result = feedback.directoryFailure(exception.getCode());
                        }
                        catch (RuntimeException exception) {
                            result = feedback.directoryFailure(DiscoveryException.Code.UNAVAILABLE);
                        }
                        final BrowseCourseDirectory.Directory loaded = result;
                        ui.execute(() -> complete.accept(loaded));
                    });
        }
        catch (RejectedExecutionException exception) {
            complete.accept(feedback.directoryFailure(DiscoveryException.Code.UNAVAILABLE));
        }
    }

    private void load(Request request, Consumer<DiscoveryException> failure) {
        feedback.status("Loading from Canvas...", true);
        try {
            worker.execute(
                    () -> {
                        try {
                            ui.execute(request.load());
                        }
                        catch (DiscoveryException exception) {
                            ui.execute(() -> failure.accept(exception));
                        }
                        catch (RuntimeException exception) {
                            ui.execute(
                                    () ->
                                            feedback.status(
                                                    "Could not load from Canvas. Try again.",
                                                    false));
                        }
                    });
        }
        catch (java.util.concurrent.RejectedExecutionException exception) {
            feedback.status("Canvas browsing is unavailable. Try again.", false);
        }
    }
}
