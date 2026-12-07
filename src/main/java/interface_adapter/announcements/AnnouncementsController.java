package interface_adapter.announcements;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import use_case.announcements.AnnouncementsException;
import use_case.announcements.AnnouncementsInputBoundary;
import use_case.announcements.AnnouncementsInputData;

/** Schedules announcement loading off the Swing event thread. */
public final class AnnouncementsController {
    private final AnnouncementsInputBoundary interactor;
    private final Executor worker;
    private final AnnouncementsErrorCallback onError;

    public AnnouncementsController(AnnouncementsInputBoundary interactor, Executor worker,
            AnnouncementsErrorCallback onError) {
        this.interactor = Objects.requireNonNull(interactor);
        this.worker = Objects.requireNonNull(worker);
        this.onError = Objects.requireNonNull(onError);
    }

    public void load(long courseId) {
        try {
            worker.execute(() -> interactor.execute(new AnnouncementsInputData(courseId)));
        }
        catch (RejectedExecutionException exception) {
            onError.present(AnnouncementsException.Code.SERVICE_BUSY);
        }
    }
}
