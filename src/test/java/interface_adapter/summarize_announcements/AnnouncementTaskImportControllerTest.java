package interface_adapter.summarize_announcements;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import org.junit.jupiter.api.Test;

import use_case.import_tasks.ImportTasksInputBoundary;
import use_case.import_tasks.ImportTasksInputData;
import use_case.import_tasks.ImportTasksOutputBoundary;

class AnnouncementTaskImportControllerTest {
    @Test
    void rejectedSchedulingPresentsServiceBusyThroughTheCallback() {
        final RecordingInteractor interactor = new RecordingInteractor();
        final RecordingError error = new RecordingError();
        final Executor rejecting = command -> {
            throw new RejectedExecutionException("pool closed");
        };

        new AnnouncementTaskImportController(interactor, rejecting, error).importSelected(List.of(candidate()));

        assertEquals(ImportTasksOutputBoundary.Failure.SERVICE_BUSY, error.failure);
        assertTrue(interactor.inputs.isEmpty());
    }

    @Test
    void acceptedSchedulingMapsCandidatesIntoTheInputData() {
        final RecordingInteractor interactor = new RecordingInteractor();
        final RecordingError error = new RecordingError();

        new AnnouncementTaskImportController(interactor, Runnable::run, error)
                .importSelected(List.of(candidate()));

        assertNull(error.failure);
        assertEquals(1, interactor.inputs.size());
        final ImportTasksInputData.Candidate mapped = interactor.inputs.get(0).candidates.get(0);
        assertEquals("https://canvas.example.edu/courses/42/discussion_topics/7", mapped.announcementUrl);
        assertEquals("Submit project", mapped.title);
        assertEquals("2026-12-15", mapped.due);
        assertEquals(LocalDate.of(2026, 12, 15), mapped.dueDate);
        assertNull(mapped.dueAt);
    }

    private static SummarizeAnnouncementsViewModel.DeadlineCandidate candidate() {
        return new SummarizeAnnouncementsViewModel.DeadlineCandidate(
                "Submit project", "2026-12-15", "by December 15",
                LocalDate.of(2026, 12, 15), null,
                "https://canvas.example.edu/courses/42/discussion_topics/7");
    }

    private static final class RecordingInteractor implements ImportTasksInputBoundary {
        private final List<ImportTasksInputData> inputs = new ArrayList<>();

        @Override
        public void execute(ImportTasksInputData input) {
            inputs.add(input);
        }
    }

    private static final class RecordingError implements ImportTasksErrorCallback {
        private ImportTasksOutputBoundary.Failure failure;

        @Override
        public void present(ImportTasksOutputBoundary.Failure reason) {
            this.failure = reason;
        }
    }
}
