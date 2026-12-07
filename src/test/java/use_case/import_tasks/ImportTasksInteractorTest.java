package use_case.import_tasks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import data_access.InMemoryAnnouncementCatalog;
import entity.Announcement;
import entity.Task;
import use_case.manage_task.ManageTaskOutputBoundary;
import use_case.manage_task.TaskHandoffInputBoundary;
import use_case.manage_task.TaskImportRequest;
import use_case.manage_task.TaskImportResult;

class ImportTasksInteractorTest {
    private static final Announcement ANNOUNCEMENT = new Announcement(
            "announcement-7", 42, "STA237 All Sections", "STA237 All Sections",
            Instant.parse("2026-12-01T15:00:00Z"), "Project update",
            "Submit the project by December 15.",
            URI.create("https://canvas.example.edu/courses/42/discussion_topics/7"));

    @Test
    void selectedCandidateIsMappedToUc1RequestWithStableImportKey() {
        final Handoff handoff = new Handoff(TaskImportResult.created("task-1"));
        final Capture output = new Capture();

        new ImportTasksInteractor(catalogWith(ANNOUNCEMENT), handoff::importTask, output)
                .execute(new ImportTasksInputData(List.of(datedCandidate())));

        assertNull(output.failure);
        assertEquals(1, output.output.outcomes.size());
        assertEquals(ImportTasksOutputData.Status.CREATED, output.output.outcomes.get(0).status);

        assertEquals("Submit project", handoff.request.title);
        assertEquals(LocalDate.of(2026, 12, 15), handoff.request.dueDate);
        assertNull(handoff.request.dueAt);
        assertEquals(ANNOUNCEMENT.getSourceUrl(), handoff.request.sourceUrl);
        assertEquals("uc5:42:announcement-7:submit project:2026-12-15", handoff.request.importKey);
        assertNull(handoff.request.deadlineId);
        assertEquals("STA237 All Sections", handoff.request.courseCode);
    }

    @Test
    void alreadyExistingTaskIsReportedAsAlreadyExists() {
        final Handoff handoff = new Handoff(TaskImportResult.alreadyExists("task-1"));
        final Capture output = new Capture();

        new ImportTasksInteractor(catalogWith(ANNOUNCEMENT), handoff::importTask, output)
                .execute(new ImportTasksInputData(List.of(datedCandidate())));

        assertEquals(ImportTasksOutputData.Status.ALREADY_EXISTS, output.output.outcomes.get(0).status);
    }

    @Test
    void missingAnnouncementAndUndatedCandidateBothFailWithoutTouchingUc1() {
        final Handoff handoff = new Handoff(TaskImportResult.created("task-1"));
        final Capture output = new Capture();
        final ImportTasksInputData.Candidate missing = new ImportTasksInputData.Candidate(
                "https://canvas.example.edu/courses/42/discussion_topics/99",
                "Unknown", "2026-12-15", LocalDate.of(2026, 12, 15), null);
        final ImportTasksInputData.Candidate undated = new ImportTasksInputData.Candidate(
                ANNOUNCEMENT.getSourceUrl().toString(), "Soon", "", null, null);

        new ImportTasksInteractor(catalogWith(ANNOUNCEMENT), handoff::importTask, output)
                .execute(new ImportTasksInputData(List.of(missing, undated)));

        assertEquals(ImportTasksOutputData.Status.FAILED, output.output.outcomes.get(0).status);
        assertEquals(ImportTasksOutputData.Status.FAILED, output.output.outcomes.get(1).status);
        assertNull(handoff.request);
    }

    @Test
    void emptySelectionIsPresentedAsInvalidInput() {
        final Handoff handoff = new Handoff(TaskImportResult.created("task-1"));
        final Capture output = new Capture();

        new ImportTasksInteractor(catalogWith(ANNOUNCEMENT), handoff::importTask, output)
                .execute(new ImportTasksInputData(List.of()));

        assertEquals(ImportTasksOutputBoundary.Failure.INVALID_INPUT, output.failure);
        assertNull(output.output);
        assertNull(handoff.request);
    }

    @Test
    void unexpectedUc1FailureBecomesFailedOutcome() {
        final Handoff handoff = new Handoff(null, new RuntimeException("storage exploded"));
        final Capture output = new Capture();

        new ImportTasksInteractor(catalogWith(ANNOUNCEMENT), handoff::importTask, output)
                .execute(new ImportTasksInputData(List.of(datedCandidate())));

        assertEquals(ImportTasksOutputData.Status.FAILED, output.output.outcomes.get(0).status);
    }

    @Test
    void uc1StorageFailureIsReportedAsFailedOutcome() {
        final Handoff handoff = new Handoff(TaskImportResult.failed(ManageTaskOutputBoundary.Failure.STORAGE_ERROR));
        final Capture output = new Capture();

        new ImportTasksInteractor(catalogWith(ANNOUNCEMENT), handoff::importTask, output)
                .execute(new ImportTasksInputData(List.of(datedCandidate())));

        assertEquals(ImportTasksOutputData.Status.FAILED, output.output.outcomes.get(0).status);
    }

    @Test
    void missingHandoffResultBecomesAFailedImport() {
        final Capture output = new Capture();

        new ImportTasksInteractor(catalogWith(ANNOUNCEMENT), request -> null, output)
                .execute(new ImportTasksInputData(List.of(datedCandidate())));

        assertEquals(ImportTasksOutputData.Status.FAILED, output.output.outcomes.get(0).status);
    }

    private static InMemoryAnnouncementCatalog catalogWith(Announcement... announcements) {
        final InMemoryAnnouncementCatalog catalog = new InMemoryAnnouncementCatalog();
        catalog.replaceAll(List.of(announcements));
        return catalog;
    }

    private static ImportTasksInputData.Candidate datedCandidate() {
        return new ImportTasksInputData.Candidate(ANNOUNCEMENT.getSourceUrl().toString(),
                "Submit project", "2026-12-15", LocalDate.of(2026, 12, 15), null);
    }

    private static final class Handoff implements TaskHandoffInputBoundary {
        private final TaskImportResult result;
        private final RuntimeException error;
        private TaskImportRequest request;

        private Handoff(TaskImportResult importResult) {
            this(importResult, null);
        }

        private Handoff(TaskImportResult importResult, RuntimeException importError) {
            this.result = importResult;
            this.error = importError;
        }

        @Override
        public TaskImportResult importTask(TaskImportRequest taskRequest) {
            this.request = taskRequest;
            if (error != null) {
                throw error;
            }
            return result;
        }

        @Override
        public List<Task> listPersonalTasks() {
            return List.of();
        }
    }

    private static final class Capture implements ImportTasksOutputBoundary {
        private ImportTasksOutputData output;
        private Failure failure;

        @Override
        public void present(ImportTasksOutputData presented) {
            this.output = presented;
        }

        @Override
        public void presentFailure(Failure reason) {
            this.failure = reason;
        }
    }
}
