
package entity;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Represents one personal To-Do task.
 * Does not depend on storage, Swing, or Canvas.
 */
public final class Task {
    private final String id;
    private final String title;
    private final boolean completed;

    // A deadline can have only a date, or an exact time.
    private final LocalDate dueDate;
    private final Instant dueAt;

    // Optional metadata for imports from UC5 and UC6.
    private final URI sourceUrl;
    private final String importKey;
    private final String deadlineId;
    private final String courseCode;

    // Constructor for a manually created task.
    public Task(String id, String title) {
        this(id, title, false, null, null,
                null, null, null, null);
    }

    // Full constructor, also used when restoring saved tasks.
    public Task(String id, String title, boolean completed,
                LocalDate dueDate, Instant dueAt,
                URI sourceUrl, String importKey,
                String deadlineId) {
        this(id, title, completed, dueDate, dueAt, sourceUrl, importKey, deadlineId, null);
    }

    public Task(String id, String title, boolean completed,
                LocalDate dueDate, Instant dueAt,
                URI sourceUrl, String importKey,
                String deadlineId, String courseCode) {

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(
                    "Task ID cannot be blank.");
        }

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException(
                    "Task title cannot be blank.");
        }

        if (dueDate != null && dueAt != null) {
            throw new IllegalArgumentException(
                    "Use either a due date or exact due time.");
        }

        if (importKey != null && importKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Import key cannot be blank.");
        }

        if (deadlineId != null && deadlineId.isBlank()) {
            throw new IllegalArgumentException(
                    "Deadline ID cannot be blank.");
        }

        if (courseCode != null && courseCode.isBlank()) {
            throw new IllegalArgumentException("Course code cannot be blank.");
        }

        if (sourceUrl != null &&
                (!"https".equalsIgnoreCase(sourceUrl.getScheme())
                        || sourceUrl.getHost() == null
                        || sourceUrl.getUserInfo() != null
                        || sourceUrl.getQuery() != null
                        || sourceUrl.getFragment() != null)) {
            throw new IllegalArgumentException(
                    "Source must be a canonical HTTPS URL.");
        }

        this.id = id;
        this.title = title.strip();
        this.completed = completed;
        this.dueDate = dueDate;
        this.dueAt = dueAt;
        this.sourceUrl = sourceUrl;
        this.importKey = importKey;
        this.deadlineId = deadlineId;
        this.courseCode = courseCode == null ? null : courseCode.strip();
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public boolean isCompleted() {
        return completed;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public URI getSourceUrl() {
        return sourceUrl;
    }

    public String getImportKey() {
        return importKey;
    }

    public String getDeadlineId() {
        return deadlineId;
    }

    public String getCourseCode() {
        return courseCode;
    }

    // Create an updated task without changing the original.
    public Task withCompleted(boolean value) {
        return new Task(id, title, value, dueDate, dueAt,
                sourceUrl, importKey, deadlineId, courseCode);
    }
}
