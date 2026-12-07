package interface_adapter.manage_task;

import java.util.List;
import java.util.stream.Collectors;

import use_case.manage_task.ManageTaskOutputBoundary;
import use_case.manage_task.ManageTaskOutputData;

/** Converts use-case results into display-ready rows and messages. */
public final class ManageTaskPresenter implements ManageTaskOutputBoundary {
    private final ManageTaskViewModel model;

    public ManageTaskPresenter(ManageTaskViewModel model) {
        this.model = model;
    }

    @Override
    public void present(ManageTaskOutputData output) {
        final List<ManageTaskViewModel.Row> rows = output.tasks.stream()
                .map(task -> {
                    String due = "Not set";
                    if (task.getDueDate() != null) {
                        due = task.getDueDate().toString();
                    }
                    else if (task.getDueAt() != null) {
                        due = task.getDueAt().toString() + " (UTC)";
                    }
                    return new ManageTaskViewModel.Row(
                            task.getId(), task.getCourseCode(), task.getTitle(), task.isCompleted(), due,
                            task.getSourceUrl() == null ? null : task.getSourceUrl().toString());
                })
                .collect(Collectors.toList());
        model.setState(new ManageTaskViewModel.State(rows, message(output.outcome)));
    }

    public void invalidInput() {
        presentFailure(Failure.INVALID_INPUT);
    }

    public void storageFailure() {
        presentFailure(Failure.STORAGE_ERROR);
    }

    @Override
    public void presentFailure(Failure reason) {
        final String message;
        switch (reason) {
            case INVALID_INPUT:
                message = "Enter a nonblank title and a valid date (YYYY-MM-DD), if supplied.";
                break;
            case TASK_NOT_FOUND:
                message = "That task no longer exists. Click Refresh.";
                break;
            case STORAGE_ERROR:
                message = "Tasks could not be loaded or saved. Check local storage.";
                break;
            default:
                message = "Could not manage the task.";
        }
        // Never show old tasks after a storage error: they may be stale.
        final List<ManageTaskViewModel.Row> rows = reason == Failure.STORAGE_ERROR
                ? List.of() : model.getState().tasks;
        model.setState(new ManageTaskViewModel.State(rows, message));
    }

    private String message(ManageTaskOutputData.Outcome outcome) {
        switch (outcome) {
            case CREATED: return "Task created.";
            case ALREADY_EXISTS: return "This task has already been imported.";
            case LISTED: return "Tasks loaded.";
            case COMPLETED: return "Task completed.";
            case REOPENED: return "Task reopened.";
            case DELETED: return "Task deleted.";
            default: return "Task list updated.";
        }
    }
}
