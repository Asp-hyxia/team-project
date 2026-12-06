
package entity;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class CalendarEntry {

    public enum Source {
        CANVAS_ASSIGNMENT,
        PERSONAL_TASK
    }

    private final String id;
    private final String title;
    private final String courseCode;
    private final LocalDate dueDate;
    private final Instant dueAt;
    private final URI sourceUrl;
    private final Source source;
    private final boolean completed;
    private final String taskId;
    private final String deadlineId;

    public CalendarEntry(
            String id,
            String title,
            String courseCode,
            LocalDate dueDate,
            Instant dueAt,
            URI sourceUrl,
            Source source,
            boolean completed,
            String taskId,
            String deadlineId) {

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Invalid calendar entry ID.");
        }

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Invalid title.");
        }

        if ((dueDate == null) == (dueAt == null)) {
            throw new IllegalArgumentException(
                    "Provide either a due date or an exact due time.");
        }

        if (source == null) {
            throw new IllegalArgumentException("Invalid source.");
        }

        this.id = id;
        this.title = title;
        this.courseCode = courseCode;
        this.dueDate = dueDate;
        this.dueAt = dueAt;
        this.sourceUrl = sourceUrl;
        this.source = source;
        this.completed = completed;
        this.taskId = taskId;
        this.deadlineId = deadlineId;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getCourseCode() {
        return courseCode;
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

    public Source getSource() {
        return source;
    }

    public boolean isCompleted() {
        return completed;
    }

    public String getTaskId() {
        return taskId;
    }

    public String getDeadlineId() {
        return deadlineId;
    }

    public boolean isAddedToTodo() {
        return taskId != null;
    }

    public LocalDate getCalendarDate(ZoneId zone) {
        if (dueAt != null) {
            return dueAt.atZone(zone).toLocalDate();
        }
        return dueDate;
    }
}
