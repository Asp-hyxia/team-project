
package use_case.deadline_briefing;

import entity.CalendarEntry;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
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

        public CalendarEntryData(CalendarEntry entry) {
            this.id = entry.getId();
            this.title = entry.getTitle();
            this.courseCode = entry.getCourseCode();
            this.dueDate = entry.getDueDate();
            this.dueAt = entry.getDueAt();
            this.sourceUrl = entry.getSourceUrl();
            this.source = entry.getSource().name();
            this.completed = entry.isCompleted();
            this.taskId = entry.getTaskId();
            this.deadlineId = entry.getDeadlineId();
            this.addedToTodo = entry.isAddedToTodo();
            this.requiresReview = entry.isRequiresReview();
            this.conflictingDates = entry.hasConflictingDates();
            this.sourceIds = entry.getSourceIds();
            this.sourceUrls = entry.getSourceUrls();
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
            List<CalendarEntry> entries,
            LocalDate startDate,
            LocalDate endDate) {

        List<CalendarEntryData> data = new ArrayList<>();

        for (CalendarEntry entry : entries) {
            data.add(new CalendarEntryData(entry));
        }

        this.entries = List.copyOf(data);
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
