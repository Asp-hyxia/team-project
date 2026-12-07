
package use_case.manage_task;

import java.util.List;
import java.util.Objects;

import entity.Task;

/**
 * Successful result of a UC1 operation.
 */
public final class ManageTaskOutputData {

    public enum Outcome {
        CREATED,
        ALREADY_EXISTS,
        LISTED,
        COMPLETED,
        REOPENED,
        DELETED
    }

    public final Outcome outcome;
    public final String taskId;
    public final List<Task> tasks;

    public ManageTaskOutputData(
            Outcome outcome,
            String taskId,
            List<Task> tasks) {
        this.outcome = Objects.requireNonNull(outcome);
        this.taskId = taskId;
        this.tasks = List.copyOf(tasks);
    }
}
