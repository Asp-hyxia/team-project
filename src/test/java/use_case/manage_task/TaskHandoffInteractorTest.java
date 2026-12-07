package use_case.manage_task;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import data_access.InMemoryTaskRepository;
import data_access.JsonTaskRepository;
import entity.Task;

class TaskHandoffInteractorTest {
    private static final URI ANNOUNCEMENT = URI.create(
            "https://canvas.example.edu/courses/42/discussion_topics/7");

    @TempDir Path temporaryDirectory;

    @Test
    void selectedAnnouncementSuggestionIsCreatedOnlyOnce() throws Exception {
        final TaskHandoffInputBoundary uc1 =
                new TaskHandoffInteractor(new InMemoryTaskRepository());
        final TaskImportRequest suggestion = new TaskImportRequest(
                "Join the project group", null, null, ANNOUNCEMENT,
                "uc5:course42:announcement7:join-group", null);

        final TaskImportResult first = uc1.importTask(suggestion);
        final TaskImportResult repeated = uc1.importTask(suggestion);

        assertEquals(TaskImportResult.Status.CREATED, first.getStatus());
        assertEquals(TaskImportResult.Status.ALREADY_EXISTS, repeated.getStatus());
        assertEquals(first.getTaskId(), repeated.getTaskId());
        assertEquals(1, uc1.listPersonalTasks().size());
        assertNull(uc1.listPersonalTasks().get(0).getDueDate());
    }

    @Test
    void uc5AndUc6DeduplicateByConfirmedDeadlineId() throws Exception {
        final TaskHandoffInputBoundary uc1 =
                new TaskHandoffInteractor(new InMemoryTaskRepository());
        final LocalDate due = LocalDate.of(2026, 12, 8);
        final TaskImportResult fromUc5 = uc1.importTask(new TaskImportRequest(
                "Submit project", due, null, ANNOUNCEMENT,
                "uc5:course42:announcement7:project", "deadline-42-9"));
        final TaskImportResult fromUc6 = uc1.importTask(new TaskImportRequest(
                "Project deadline", due, null,
                URI.create("https://canvas.example.edu/courses/42/assignments/9"),
                "uc6:course42:assignment9", "deadline-42-9"));

        assertEquals(TaskImportResult.Status.CREATED, fromUc5.getStatus());
        assertEquals(TaskImportResult.Status.ALREADY_EXISTS, fromUc6.getStatus());
        assertEquals(fromUc5.getTaskId(), fromUc6.getTaskId());
        assertEquals(1, uc1.listPersonalTasks().size());
    }

    @Test
    void duplicateDetectionSurvivesRestart() throws Exception {
        final Path file = temporaryDirectory.resolve("tasks.json");
        final TaskImportRequest request = new TaskImportRequest(
                "Assignment", null, Instant.parse("2026-12-10T20:00:00Z"),
                ANNOUNCEMENT, "uc5:42:7:assignment", "deadline-42-10");
        final TaskImportResult first = new TaskHandoffInteractor(
                new JsonTaskRepository(file)).importTask(request);
        final TaskHandoffInputBoundary reopened = new TaskHandoffInteractor(
                new JsonTaskRepository(file));
        final TaskImportResult second = reopened.importTask(request);

        assertEquals(TaskImportResult.Status.CREATED, first.getStatus());
        assertEquals(TaskImportResult.Status.ALREADY_EXISTS, second.getStatus());
        assertEquals(first.getTaskId(), second.getTaskId());
        assertEquals(Instant.parse("2026-12-10T20:00:00Z"),
                reopened.listPersonalTasks().get(0).getDueAt());
    }

    @Test
    void invalidSuggestionReturnsFailedWithoutCreatingTask() throws Exception {
        final TaskHandoffInputBoundary uc1 =
                new TaskHandoffInteractor(new InMemoryTaskRepository());
        final TaskImportResult invalid = uc1.importTask(new TaskImportRequest(
                "  ", null, null, ANNOUNCEMENT, "a-key", null));

        assertEquals(TaskImportResult.Status.FAILED, invalid.getStatus());
        assertEquals(ManageTaskOutputBoundary.Failure.INVALID_INPUT,
                invalid.getFailure());
        assertTrue(uc1.listPersonalTasks().isEmpty());
    }

    @Test
    void importsRequireAStableKeyOrConfirmedDeadlineId() {
        final TaskHandoffInputBoundary uc1 =
                new TaskHandoffInteractor(new InMemoryTaskRepository());
        final TaskImportResult invalid = uc1.importTask(new TaskImportRequest(
                "A task", null, null, ANNOUNCEMENT, null, null));
        assertEquals(TaskImportResult.Status.FAILED, invalid.getStatus());
    }

    @Test
    void snapshotIncludesManualAndUndatedTasksAndCannotBeModified() throws Exception {
        final InMemoryTaskRepository repo = new InMemoryTaskRepository();
        repo.save(new Task("manual-1", "Review lecture notes"));
        final TaskHandoffInputBoundary uc1 = new TaskHandoffInteractor(repo);

        final List<Task> snapshot = uc1.listPersonalTasks();
        assertEquals(1, snapshot.size());
        assertNull(snapshot.get(0).getDueAt());
        assertFalse(snapshot.get(0).isCompleted());
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
        assertEquals(1, repo.findAll().size());
    }

    @Test
    void nullImportReturnsInvalidInputFailure() {
        final TaskHandoffInputBoundary uc1 =
                new TaskHandoffInteractor(new InMemoryTaskRepository());
        final TaskImportResult result = uc1.importTask(null);
        assertEquals(TaskImportResult.Status.FAILED, result.getStatus());
        assertEquals(ManageTaskOutputBoundary.Failure.INVALID_INPUT,
                result.getFailure());
    }
}
