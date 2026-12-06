package use_case.manage_task;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A selected UC5 suggestion or a selected UC6 deadline.
 * The calling feature owns the stable import key and deadline ID.
 */
public final class TaskImportRequest {
    public final String title;
    public final LocalDate dueDate;
    public final Instant dueAt;
    public final URI sourceUrl;
    public final String importKey;
    public final String deadlineId;
    public final String courseCode;

    public TaskImportRequest(String title,
                             LocalDate dueDate,
                             Instant dueAt,
                             URI sourceUrl,
                             String importKey,
                             String deadlineId) {
        this(title, dueDate, dueAt, sourceUrl, importKey, deadlineId, null);
    }

    public TaskImportRequest(String title,
                             LocalDate dueDate,
                             Instant dueAt,
                             URI sourceUrl,
                             String importKey,
                             String deadlineId,
                             String courseCode) {
        this.title = title;
        this.dueDate = dueDate;
        this.dueAt = dueAt;
        this.sourceUrl = sourceUrl;
        this.importKey = importKey;
        this.deadlineId = deadlineId;
        this.courseCode = courseCode;
    }
}
