package use_case.deadline_briefing;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class DeadlineBriefingOutputData {

    public static final class CalendarEntryData {

        public final String id;
        public final String title;
        public final String courseCode;
        public final LocalDate dueDate;
        public final Instant dueAt;
        public final URI sourceUrl;
        public final String source;
        public final boolean completed;
        public final String taskId;
        public final String deadlineId;
        public final boolean addedToTodo;
        public final boolean requiresReview;
        public final boolean conflictingDates;
        public final List<String> sourceIds;
        public final List<URI> sourceUrls;

        public CalendarEntryData(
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
                boolean addedToTodo,
                boolean requiresReview,
                boolean conflictingDates,
                List<String> sourceIds,
                List<URI> sourceUrls) {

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
            this.requiresReview = requiresReview;
            this.conflictingDates = conflictingDates;
            this.sourceIds = sourceIds;
            this.sourceUrls = sourceUrls;
        }
    }

    private final List<CalendarEntryData> entries;
    private List<String> warnings = List.of();

    public List<String> getWarnings() {
        return warnings;
    }

    public DeadlineBriefingOutputData withWarnings(
            List<String> warnings) {
        this.warnings = List.copyOf(warnings);
        return this;
    }

    private final LocalDate startDate;
    private final LocalDate endDate;

    public DeadlineBriefingOutputData(
            List<CalendarEntryData> entries,
            LocalDate startDate,
            LocalDate endDate) {

        this.entries = List.copyOf(entries);
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public List<CalendarEntryData> getEntries() {
        return entries;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }
}