
package use_case.manage_task;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Input data for UC1 task operations.
 */
public final class ManageTaskInputData {

    public enum Action {
        CREATE, LIST, COMPLETE, REOPEN, DELETE, IMPORT
    }

    public final Action action;
    public final String taskId;
    public final String title;
    public final LocalDate dueDate;
    public final Instant dueAt;
    public final URI sourceUrl;
    public final String importKey;
    public final String deadlineId;
    public final String courseCode;

    private ManageTaskInputData(
            Action action,
            String taskId,
            String title,
            LocalDate dueDate,
            Instant dueAt,
            URI sourceUrl,
            String importKey,
            String deadlineId,
            String courseCode) {
        this.action = action;
        this.taskId = taskId;
        this.title = title;
        this.dueDate = dueDate;
        this.dueAt = dueAt;
        this.sourceUrl = sourceUrl;
        this.importKey = importKey;
        this.deadlineId = deadlineId;
        this.courseCode = courseCode;
    }

    public static ManageTaskInputData create(
            String title) {
        return create(title, null);
    }

    public static ManageTaskInputData create(
            String title, LocalDate dueDate) {
        return new ManageTaskInputData(
                Action.CREATE, null, title, dueDate,
                null, null, null, null, null);
    }

    public static ManageTaskInputData createTimed(
            String title, Instant dueAt) {
        return new ManageTaskInputData(
                Action.CREATE, null, title, null,
                dueAt, null, null, null, null);
    }

    public static ManageTaskInputData list() {
        return new ManageTaskInputData(
                Action.LIST, null, null, null,
                null, null, null, null, null);
    }

    public static ManageTaskInputData complete(
            String taskId) {
        return new ManageTaskInputData(
                Action.COMPLETE, taskId, null, null,
                null, null, null, null, null);
    }

    public static ManageTaskInputData reopen(
            String taskId) {
        return new ManageTaskInputData(
                Action.REOPEN, taskId, null, null,
                null, null, null, null, null);
    }

    public static ManageTaskInputData delete(
            String taskId) {
        return new ManageTaskInputData(
                Action.DELETE, taskId, null, null,
                null, null, null, null, null);
    }

    public static ManageTaskInputData importTask(
            String title,
            LocalDate dueDate,
            Instant dueAt,
            URI sourceUrl,
            String importKey,
            String deadlineId) {
        return importTask(title, dueDate, dueAt, sourceUrl, importKey, deadlineId, null);
    }

    public static ManageTaskInputData importTask(
            String title,
            LocalDate dueDate,
            Instant dueAt,
            URI sourceUrl,
            String importKey,
            String deadlineId,
            String courseCode) {
        return new ManageTaskInputData(
                Action.IMPORT, null, title, dueDate,
                dueAt, sourceUrl, importKey, deadlineId, courseCode);
    }
}
