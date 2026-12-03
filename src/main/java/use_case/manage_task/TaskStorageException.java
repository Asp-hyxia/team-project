
package use_case.manage_task;

public class TaskStorageException extends Exception {

    public TaskStorageException(String message) {
        super(message);
    }

    public TaskStorageException(
            String message, Throwable cause) {
        super(message, cause);
    }
}
