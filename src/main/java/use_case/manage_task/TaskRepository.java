
package use_case.manage_task;

import java.util.List;
import java.util.Optional;

import entity.Task;

public interface TaskRepository {

    // Save a new task or update an existing task.
    void save(Task task) throws TaskStorageException;

    // Find a task by its unique ID.
    Optional<Task> findById(String id)
            throws TaskStorageException;

    // Get every stored task.
    List<Task> findAll() throws TaskStorageException;

    // Look up imported tasks to avoid duplicates.
    Optional<Task> findByImportKey(String importKey)
            throws TaskStorageException;

    Optional<Task> findByDeadlineId(String deadlineId)
            throws TaskStorageException;

    // Return true if a task was deleted.
    boolean deleteById(String id)
            throws TaskStorageException;
}
