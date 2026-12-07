
package use_case.manage_task;

import static use_case.manage_task.ManageTaskOutputBoundary.Failure;
import static use_case.manage_task.ManageTaskOutputData.Outcome;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import entity.Task;

/**
 * UC1 business logic.
 * No Swing, JSON, or Canvas dependencies.
 */
public final class ManageTaskInteractor
        implements ManageTaskInputBoundary {

    private final TaskRepository repository;
    private final ManageTaskOutputBoundary presenter;

    public ManageTaskInteractor(
            TaskRepository repository,
            ManageTaskOutputBoundary presenter) {
        this.repository = Objects.requireNonNull(repository);
        this.presenter = Objects.requireNonNull(presenter);
    }

    @Override
    public void execute(ManageTaskInputData input) {
        if (input == null || input.action == null) {
            presenter.presentFailure(Failure.INVALID_INPUT);
            return;
        }

        try {
            switch (input.action) {
                case CREATE:
                    addTask(input, false);
                    break;
                case IMPORT:
                    addTask(input, true);
                    break;
                case LIST:
                    publish(Outcome.LISTED, null);
                    break;
                case COMPLETE:
                    changeCompletion(input.taskId, true);
                    break;
                case REOPEN:
                    changeCompletion(input.taskId, false);
                    break;
                case DELETE:
                    deleteTask(input.taskId);
                    break;
                default:
                    presenter.presentFailure(
                            Failure.INVALID_INPUT);
            }
        }
        catch (TaskStorageException exception) {
            presenter.presentFailure(Failure.STORAGE_ERROR);
        }
    }

    /**
     * Creates a manual task or imports a sourced task.
     */
    private void addTask(
            ManageTaskInputData input,
            boolean imported) throws TaskStorageException {

        if (imported &&
                (input.sourceUrl == null ||
                        (input.importKey == null &&
                                input.deadlineId == null))) {
            presenter.presentFailure(Failure.INVALID_INPUT);
            return;
        }

        // Task constructor validates title, dates,
        // source URL and identifiers.
        Task candidate;

        try {
            candidate = new Task(
                    UUID.randomUUID().toString(),
                    input.title,
                    false,
                    input.dueDate,
                    input.dueAt,
                    input.sourceUrl,
                    input.importKey,
                    input.deadlineId,
                    input.courseCode);
        }
        catch (IllegalArgumentException exception) {
            presenter.presentFailure(Failure.INVALID_INPUT);
            return;
        }

        if (imported) {
            Optional<Task> byKey = input.importKey == null
                    ? Optional.empty()
                    : repository.findByImportKey(input.importKey);

            Optional<Task> byDeadline =
                    input.deadlineId == null
                            ? Optional.empty()
                            : repository.findByDeadlineId(
                            input.deadlineId);

            // Avoid merging two different tasks accidentally.
            if (byKey.isPresent() && byDeadline.isPresent()
                    && !byKey.get().getId().equals(
                    byDeadline.get().getId())) {
                presenter.presentFailure(Failure.INVALID_INPUT);
                return;
            }

            Optional<Task> existing = byDeadline.isPresent()
                    ? byDeadline : byKey;

            if (existing.isPresent()) {
                publish(Outcome.ALREADY_EXISTS,
                        existing.get().getId());
                return;
            }
        }

        repository.save(candidate);
        publish(Outcome.CREATED, candidate.getId());
    }

    /**
     * Marks a task complete or reopens it.
     */
    private void changeCompletion(
            String taskId,
            boolean completed) throws TaskStorageException {

        if (taskId == null || taskId.isBlank()) {
            presenter.presentFailure(Failure.INVALID_INPUT);
            return;
        }

        Optional<Task> existing = repository.findById(taskId);

        if (existing.isEmpty()) {
            presenter.presentFailure(Failure.TASK_NOT_FOUND);
            return;
        }

        final Task updated = existing.get().withCompleted(completed);
        repository.save(updated);

        publish(
                completed ? Outcome.COMPLETED : Outcome.REOPENED,
                taskId);
    }

    /**
     * Deletes a task by its local ID.
     */
    private void deleteTask(
            String taskId) throws TaskStorageException {

        if (taskId == null || taskId.isBlank()) {
            presenter.presentFailure(Failure.INVALID_INPUT);
            return;
        }

        if (!repository.deleteById(taskId)) {
            presenter.presentFailure(Failure.TASK_NOT_FOUND);
            return;
        }

        publish(Outcome.DELETED, taskId);
    }

    /**
     * Sends the updated task list to the Presenter.
     */
    private void publish(
            Outcome outcome,
            String taskId) throws TaskStorageException {

        presenter.present(new ManageTaskOutputData(
                outcome, taskId, repository.findAll()));
    }
}
