package use_case.manage_task;

import java.util.Objects;

/** One result per selected import, including duplicate and failure outcomes. */
public final class TaskImportResult {
    public enum Status { CREATED, ALREADY_EXISTS, FAILED }

    private final Status status;
    private final String taskId;
    private final ManageTaskOutputBoundary.Failure failure;

    private TaskImportResult(Status status, String taskId,
                             ManageTaskOutputBoundary.Failure failure) {
        this.status = Objects.requireNonNull(status);
        this.taskId = taskId;
        this.failure = failure;
    }

    public static TaskImportResult created(String taskId) {
        return new TaskImportResult(Status.CREATED,
                Objects.requireNonNull(taskId), null);
    }

    public static TaskImportResult alreadyExists(String taskId) {
        return new TaskImportResult(Status.ALREADY_EXISTS,
                Objects.requireNonNull(taskId), null);
    }

    public static TaskImportResult failed(ManageTaskOutputBoundary.Failure failure) {
        return new TaskImportResult(Status.FAILED, null,
                Objects.requireNonNull(failure));
    }

    public Status getStatus() {
        return status;
    }

    public String getTaskId() {
        return taskId;
    }

    public ManageTaskOutputBoundary.Failure getFailure() {
        return failure;
    }
}
