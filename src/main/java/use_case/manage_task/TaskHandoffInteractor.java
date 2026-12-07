package use_case.manage_task;

import java.util.List;
import java.util.Objects;

import entity.Task;

/**
 * Adapts UC1's existing create-task boundary to the synchronous handoff
 * required by UC5 and UC6, without duplicating import/deduplication rules.
 * Call this on a worker thread, not the Swing event-dispatch thread.
 */
public final class TaskHandoffInteractor implements TaskHandoffInputBoundary {
    private final TaskRepository repository;

    public TaskHandoffInteractor(TaskRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    @Override
    public synchronized TaskImportResult importTask(TaskImportRequest request) {
        if (request == null) {
            return TaskImportResult.failed(
                    ManageTaskOutputBoundary.Failure.INVALID_INPUT);
        }

        final CaptureOutput output = new CaptureOutput();
        ManageTaskInputData input = ManageTaskInputData.importTask(
                request.title,
                request.dueDate,
                request.dueAt,
                request.sourceUrl,
                request.importKey,
                request.deadlineId,
                request.courseCode);

        // Reuse UC1's single implementation of validation and deduplication.
        try {
            new ManageTaskInteractor(repository, output).execute(input);
        }
        catch (RuntimeException exception) {
            return TaskImportResult.failed(
                    ManageTaskOutputBoundary.Failure.STORAGE_ERROR);
        }

        if (output.result == null) {
            return TaskImportResult.failed(
                    ManageTaskOutputBoundary.Failure.STORAGE_ERROR);
        }
        return output.result;
    }

    @Override
    public List<Task> listPersonalTasks() throws TaskStorageException {
        // Task is immutable and List.copyOf prevents callers changing the list.
        return List.copyOf(repository.findAll());
    }

    private static final class CaptureOutput implements ManageTaskOutputBoundary {
        private TaskImportResult result;

        @Override
        public void present(ManageTaskOutputData output) {
            if (output.outcome == ManageTaskOutputData.Outcome.CREATED) {
                result = TaskImportResult.created(output.taskId);
            }
            else if (output.outcome == ManageTaskOutputData.Outcome.ALREADY_EXISTS) {
                result = TaskImportResult.alreadyExists(output.taskId);
            }
            else {
                result = TaskImportResult.failed(Failure.INVALID_INPUT);
            }
        }

        @Override
        public void presentFailure(Failure reason) {
            result = TaskImportResult.failed(reason);
        }
    }
}
