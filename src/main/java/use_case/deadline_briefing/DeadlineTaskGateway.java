package use_case.deadline_briefing;

import java.util.List;

import entity.Task;
import use_case.manage_task.TaskImportRequest;
import use_case.manage_task.TaskImportResult;
import use_case.manage_task.TaskStorageException;

/**
 * Provides task access for deadline briefing.
 */
public interface DeadlineTaskGateway {

    TaskImportResult importTask(TaskImportRequest request);

    List<Task> listPersonalTasks() throws TaskStorageException;
}
