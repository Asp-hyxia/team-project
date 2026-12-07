package interface_adapter.announcements;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import org.junit.jupiter.api.Test;

import use_case.announcements.AnnouncementsException;
import use_case.announcements.AnnouncementsInputBoundary;
import use_case.announcements.AnnouncementsInputData;

class AnnouncementsControllerTest {
    private static final class RecordingInteractor implements AnnouncementsInputBoundary {
        private final List<Long> loaded = new ArrayList<>();

        @Override
        public void execute(AnnouncementsInputData input) {
            loaded.add(input.courseId);
        }
    }

    private static final class RecordingError implements AnnouncementsErrorCallback {
        private AnnouncementsException.Code code;

        @Override
        public void present(AnnouncementsException.Code code) {
            this.code = code;
        }
    }

    @Test
    void rejectedSchedulingPresentsServiceBusyThroughTheCallback() {
        final RecordingInteractor interactor = new RecordingInteractor();
        final RecordingError error = new RecordingError();
        final Executor rejecting = command -> {
            throw new RejectedExecutionException("pool closed");
        };

        new AnnouncementsController(interactor, rejecting, error).load(42);

        assertEquals(AnnouncementsException.Code.SERVICE_BUSY, error.code);
        assertTrue(interactor.loaded.isEmpty());
    }

    @Test
    void acceptedSchedulingRunsTheInteractorAndLeavesTheCallbackAlone() {
        final RecordingInteractor interactor = new RecordingInteractor();
        final RecordingError error = new RecordingError();

        new AnnouncementsController(interactor, Runnable::run, error).load(42);

        assertEquals(List.of(42L), interactor.loaded);
        assertNull(error.code);
    }
}
