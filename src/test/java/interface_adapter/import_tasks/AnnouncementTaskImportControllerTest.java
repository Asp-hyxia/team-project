package interface_adapter.import_tasks;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import org.junit.jupiter.api.Test;
import use_case.import_tasks.ImportTasksInputBoundary;
import use_case.import_tasks.ImportTasksInputData;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class AnnouncementTaskImportControllerTest {
    private static final class RecordingInteractor implements ImportTasksInputBoundary {
        private final List<ImportTasksInputData> inputs = new ArrayList<>();

        @Override
        public void execute(ImportTasksInputData input) {
            inputs.add(input);
        }
    }

    private static AnnouncementTaskImportController.Candidate candidate() {
        return new AnnouncementTaskImportController.Candidate(
                "https://canvas.example.edu/courses/42/discussion_topics/7", "Submit project", "2026-12-15",
                LocalDate.of(2026, 12, 15), null);
    }

    @Test
    void rejectedSchedulingPresentsServiceBusyThroughTheCallback() {
        RecordingInteractor interactor = new RecordingInteractor();
        AtomicBoolean rejected = new AtomicBoolean();
        Executor rejecting = command -> { throw new RejectedExecutionException("pool closed"); };

        new AnnouncementTaskImportController(interactor, rejecting, () -> rejected.set(true)).importSelected(List.of(candidate()));

        assertTrue(rejected.get());
        assertTrue(interactor.inputs.isEmpty());
    }

    @Test
    void acceptedSchedulingPassesCandidatesToTheInteractor() {
        RecordingInteractor interactor = new RecordingInteractor();
        AtomicBoolean rejected = new AtomicBoolean();

        new AnnouncementTaskImportController(interactor, Runnable::run, () -> rejected.set(true))
                .importSelected(List.of(candidate()));

        assertFalse(rejected.get());
        assertEquals(1, interactor.inputs.size());
        ImportTasksInputData.Candidate mapped = interactor.inputs.get(0).candidates.get(0);
        assertEquals("https://canvas.example.edu/courses/42/discussion_topics/7", mapped.announcementUrl);
        assertEquals("Submit project", mapped.title);
        assertEquals("2026-12-15", mapped.due);
        assertEquals(LocalDate.of(2026, 12, 15), mapped.dueDate);
        assertNull(mapped.dueAt);
    }
}
