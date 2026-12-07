package use_case.manage_task;

import java.util.List;

import entity.Task;

/**
 * UC1 entry point exposed to UC5 and UC6.
 * Imports return an individual outcome; snapshots do not modify tasks.
 */
public interface TaskHandoffInputBoundary {
    TaskImportResult importTask(TaskImportRequest request);

    List<Task> listPersonalTasks() throws TaskStorageException;
}
