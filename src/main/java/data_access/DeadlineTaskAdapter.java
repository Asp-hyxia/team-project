package data_access;

import java.util.List;

import entity.Task;
import use_case.deadline_briefing.DeadlineTaskGateway;
import use_case.manage_task.TaskHandoffInputBoundary;
import use_case.manage_task.TaskImportRequest;
import use_case.manage_task.TaskImportResult;
import use_case.manage_task.TaskStorageException;

/**
 * Connects deadline briefing to the shared task use case.
 */
public final class DeadlineTaskAdapter implements DeadlineTaskGateway {

    private final TaskHandoffInputBoundary taskHandoff;

    public DeadlineTaskAdapter(TaskHandoffInputBoundary taskHandoff) {
        this.taskHandoff = taskHandoff;
    }

    @Override
    public TaskImportResult importTask(TaskImportRequest request) {
        return taskHandoff.importTask(request);
    }

    @Override
    public List<Task> listPersonalTasks() throws TaskStorageException {
        return taskHandoff.listPersonalTasks();
    }
}
