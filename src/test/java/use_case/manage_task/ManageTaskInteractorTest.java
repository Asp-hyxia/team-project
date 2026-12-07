
package use_case.manage_task;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import data_access.InMemoryTaskRepository;
import entity.Task;

class ManageTaskInteractorTest {

    private static final class Capture
            implements ManageTaskOutputBoundary {

        ManageTaskOutputData output;
        Failure failure;

        @Override
        public void present(ManageTaskOutputData result) {
            output = result;
            failure = null;
        }

        @Override
        public void presentFailure(Failure reason) {
            failure = reason;
            output = null;
        }
    }

    @Test
    void createAndListTasks() {
        final InMemoryTaskRepository repo =
                new InMemoryTaskRepository();
        final Capture capture = new Capture();

        final ManageTaskInteractor interactor =
                new ManageTaskInteractor(repo, capture);

        interactor.execute(
                ManageTaskInputData.create("Study CSC207"));

        assertNull(capture.failure);
        assertEquals(
                ManageTaskOutputData.Outcome.CREATED,
                capture.output.outcome);
        assertEquals(1, capture.output.tasks.size());

        final Task task = capture.output.tasks.get(0);
        assertEquals("Study CSC207", task.getTitle());
        assertFalse(task.isCompleted());

        interactor.execute(ManageTaskInputData.list());

        assertEquals(
                ManageTaskOutputData.Outcome.LISTED,
                capture.output.outcome);
        assertEquals(1, capture.output.tasks.size());
    }

    @Test
    void completeReopenAndDeleteTask() {
        final InMemoryTaskRepository repo =
                new InMemoryTaskRepository();
        final Capture capture = new Capture();

        final ManageTaskInteractor interactor =
                new ManageTaskInteractor(repo, capture);

        interactor.execute(
                ManageTaskInputData.create("Finish homework"));

        final String id = capture.output.taskId;

        interactor.execute(
                ManageTaskInputData.complete(id));
        assertTrue(capture.output.tasks.get(0).isCompleted());

        interactor.execute(
                ManageTaskInputData.reopen(id));
        assertFalse(capture.output.tasks.get(0).isCompleted());

        interactor.execute(
                ManageTaskInputData.delete(id));

        assertEquals(
                ManageTaskOutputData.Outcome.DELETED,
                capture.output.outcome);
        assertTrue(capture.output.tasks.isEmpty());
    }

    @Test
    void rejectBlankTaskTitle() {
        final Capture capture = new Capture();

        final ManageTaskInteractor interactor =
                new ManageTaskInteractor(
                        new InMemoryTaskRepository(), capture);

        interactor.execute(
                ManageTaskInputData.create("   "));

        assertEquals(
                ManageTaskOutputBoundary.Failure.INVALID_INPUT,
                capture.failure);
    }

    @Test
    void rejectMissingTask() {
        final Capture capture = new Capture();

        final ManageTaskInteractor interactor =
                new ManageTaskInteractor(
                        new InMemoryTaskRepository(), capture);

        interactor.execute(
                ManageTaskInputData.complete("missing-id"));

        assertEquals(
                ManageTaskOutputBoundary.Failure.TASK_NOT_FOUND,
                capture.failure);
    }

    @Test
    void importDoesNotCreateDuplicates() {
        final InMemoryTaskRepository repo =
                new InMemoryTaskRepository();
        final Capture capture = new Capture();

        final ManageTaskInteractor interactor =
                new ManageTaskInteractor(repo, capture);

        final URI source = URI.create(
                "https://q.utoronto.ca/courses/1/assignments/2");

        final ManageTaskInputData first =
                ManageTaskInputData.importTask(
                        "Submit assignment",
                        LocalDate.of(2026, 12, 4),
                        null,
                        source,
                        "import-2",
                        "deadline-2");

        interactor.execute(first);
        final String originalId = capture.output.taskId;

        assertEquals(
                ManageTaskOutputData.Outcome.CREATED,
                capture.output.outcome);

        // Import exactly the same task again.
        interactor.execute(first);

        assertEquals(
                ManageTaskOutputData.Outcome.ALREADY_EXISTS,
                capture.output.outcome);
        assertEquals(originalId, capture.output.taskId);

        // A different import key but the same deadline.
        interactor.execute(
                ManageTaskInputData.importTask(
                        "Assignment from UC6",
                        LocalDate.of(2026, 12, 4),
                        null,
                        source,
                        "another-key",
                        "deadline-2"));

        assertEquals(
                ManageTaskOutputData.Outcome.ALREADY_EXISTS,
                capture.output.outcome);
        assertEquals(1, capture.output.tasks.size());
    }

    @Test
    void rejectsInvalidTaskCommands() {
        final Capture capture = new Capture();
        final ManageTaskInteractor interactor = new ManageTaskInteractor(
                new InMemoryTaskRepository(), capture);

        interactor.execute(null);
        assertEquals(ManageTaskOutputBoundary.Failure.INVALID_INPUT,
                capture.failure);

        interactor.execute(ManageTaskInputData.complete(null));
        assertEquals(ManageTaskOutputBoundary.Failure.INVALID_INPUT,
                capture.failure);

        interactor.execute(ManageTaskInputData.delete(" "));
        assertEquals(ManageTaskOutputBoundary.Failure.INVALID_INPUT,
                capture.failure);

        interactor.execute(ManageTaskInputData.delete("missing-id"));
        assertEquals(ManageTaskOutputBoundary.Failure.TASK_NOT_FOUND,
                capture.failure);
    }

    @Test
    void createTimedInputDataIsSupported() {
        final Instant due = Instant.parse("2026-12-10T15:00:00Z");
        final ManageTaskInputData input =
                ManageTaskInputData.createTimed("Study Java", due);

        assertEquals(ManageTaskInputData.Action.CREATE, input.action);
        assertEquals("Study Java", input.title);
        assertEquals(due, input.dueAt);
        assertNull(input.dueDate);
    }

    @Test
    void taskStorageExceptionPreservesMessage() {
        final TaskStorageException exception =
                new TaskStorageException("Storage unavailable");

        assertEquals("Storage unavailable", exception.getMessage());
    }
}
