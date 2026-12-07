package interface_adapter.summarize_announcements;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import use_case.summarize_announcements.SummarizeAnnouncementsException;
import use_case.summarize_announcements.SummarizeAnnouncementsInputBoundary;
import use_case.summarize_announcements.SummarizeAnnouncementsInputData;

/** Runs UC5 analysis off the Event Dispatch Thread; never touches Swing or a concrete gateway. */
public final class SummarizeAnnouncementsController {
    private final SummarizeAnnouncementsInputBoundary interactor;
    private final Executor worker;
    private final Consumer<SummarizeAnnouncementsException.Code> onFailure;
    private final AtomicBoolean running = new AtomicBoolean();

    public SummarizeAnnouncementsController(SummarizeAnnouncementsInputBoundary interactor, Executor worker,
            Consumer<SummarizeAnnouncementsException.Code> onFailure) {
        this.interactor = Objects.requireNonNull(interactor);
        this.worker = Objects.requireNonNull(worker);
        this.onFailure = Objects.requireNonNull(onFailure);
    }

    /** Silently ignores a second request while one is in flight. */
    public void summarize(String announcementUrl) {
        summarizeAll(List.of(announcementUrl));
    }

    /** Analyzes the requested announcements sequentially on one worker task. */
    public void summarizeAll(List<String> announcementUrls) {
        summarizeAll(announcementUrls, () -> { });
    }

    /**
     * Runs the completion action after the selected batch has been processed.
     *
     * @param announcementUrls the Canvas URLs to analyze
     * @param finished the callback invoked when the request has finished
     */
    public void summarizeAll(List<String> announcementUrls, Runnable finished) {
        if (!running.compareAndSet(false, true)) {
            finished.run();
            return;
        }
        try {
            worker.execute(() -> analyzeBatch(announcementUrls, finished));
        }
        catch (RejectedExecutionException exception) {
            running.set(false);
            onFailure.accept(SummarizeAnnouncementsException.Code.SERVICE_BUSY);
            finished.run();
        }
    }

    private void analyzeBatch(List<String> announcementUrls, Runnable finished) {
        try {
            for (String announcementUrl : announcementUrls) {
                try {
                    interactor.execute(new SummarizeAnnouncementsInputData(announcementUrl));
                }
                catch (RuntimeException exception) {
                    onFailure.accept(SummarizeAnnouncementsException.Code.UNEXPECTED_FAILURE);
                }
            }
        }
        finally {
            running.set(false);
            finished.run();
        }
    }
}
