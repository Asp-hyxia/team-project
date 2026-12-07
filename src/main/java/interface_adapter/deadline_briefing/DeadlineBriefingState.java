
package interface_adapter.deadline_briefing;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

public class DeadlineBriefingState {

    public static final class Row {

        private final String id;
        private final String title;
        private final String courseCode;
        private final LocalDate dueDate;
        private final Instant dueAt;
        private final URI sourceUrl;
        private final String source;
        private final boolean completed;
        private final String taskId;
        private final String deadlineId;
        private final boolean addedToTodo;
        private boolean requiresReview;
        private boolean conflictingDates;
        private List<String> sourceIds = List.of();
        private List<URI> sourceUrls = List.of();

        public Row withReviewInformation(
                boolean requiresReview,
                boolean conflictingDates,
                List<String> sourceIds,
                List<URI> sourceUrls) {
            final Row row = new Row(
                    id, title, courseCode,
                    dueDate, dueAt, sourceUrl,
                    source, completed, taskId,
                    deadlineId, addedToTodo
            );
            row.requiresReview = requiresReview;
            row.conflictingDates = conflictingDates;
            row.sourceIds = List.copyOf(sourceIds);
            row.sourceUrls = List.copyOf(sourceUrls);
            return row;
        }

        public boolean isRequiresReview() {
            return requiresReview;
        }

        public boolean hasConflictingDates() {
            return conflictingDates;
        }

        public List<String> getSourceIds() {
            return sourceIds;
        }

        public List<URI> getSourceUrls() {
            return sourceUrls;
        }

        public Row(
                String id,
                String title,
                String courseCode,
                LocalDate dueDate,
                Instant dueAt,
                URI sourceUrl,
                String source,
                boolean completed,
                String taskId,
                String deadlineId,
                boolean addedToTodo) {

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
            this.addedToTodo = addedToTodo;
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

        public String getSource() {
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
            return addedToTodo;
        }

        public LocalDate getCalendarDate(ZoneId zone) {
            if (dueAt != null) {
                return dueAt.atZone(zone).toLocalDate();
            }
            return dueDate;
        }
    }

    private final List<Row> rows;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final String errorMessage;
    private List<String> warnings = List.of();

    public List<String> getWarnings() {
        return warnings;
    }

    public DeadlineBriefingState withWarnings(
            List<String> warnings) {
        this.warnings = List.copyOf(warnings);
        return this;
    }

    public DeadlineBriefingState(
            List<Row> rows,
            LocalDate startDate,
            LocalDate endDate,
            String errorMessage) {

        this.rows = List.copyOf(rows);
        this.startDate = startDate;
        this.endDate = endDate;
        this.errorMessage = errorMessage;
    }

    public List<Row> getRows() {
        return rows;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}
