package use_case.import_tasks;

import use_case.manage_task.TaskImportRequest;
import use_case.manage_task.TaskImportResult;

/** Imports one validated announcement suggestion into the shared task list. */
@FunctionalInterface
public interface TaskImportGateway {
    TaskImportResult importTask(TaskImportRequest request);
}
