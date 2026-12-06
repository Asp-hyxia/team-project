
package use_case.deadline_briefing;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;

public final class DeadlineTaskImportInputData {

    private final String title;
    private final String courseCode;
    private final LocalDate dueDate;
    private final Instant dueAt;
    private final URI sourceUrl;
    private final String deadlineId;

    public DeadlineTaskImportInputData(
            String title,
            String courseCode,
            LocalDate dueDate,
            Instant dueAt,
            URI sourceUrl,
            String deadlineId) {

        this.title = title;
        this.courseCode = courseCode;
        this.dueDate = dueDate;
        this.dueAt = dueAt;
        this.sourceUrl = sourceUrl;
        this.deadlineId = deadlineId;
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

    public String getDeadlineId() {
        return deadlineId;
    }
}
