package interface_adapter.deadline_briefing;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class DeadlineBriefingState {

    public static final class Row {

        private final long id;
        private final String title;
        private final Instant dueAt;
        private final URI sourceUrl;

        public Row(long id,
                   String title,
                   Instant dueAt,
                   URI sourceUrl) {
            this.id = id;
            this.title = title;
            this.dueAt = dueAt;
            this.sourceUrl = sourceUrl;
        }

        public long getId() {
            return id;
        }

        public String getTitle() {
            return title;
        }

        public Instant getDueAt() {
            return dueAt;
        }

        public URI getSourceUrl() {
            return sourceUrl;
        }
    }

    private final List<Row> deadlines;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final String errorMessage;

    public DeadlineBriefingState(
            List<Row> deadlines,
            LocalDate startDate,
            LocalDate endDate,
            String errorMessage) {

        this.deadlines = List.copyOf(deadlines);
        this.startDate = startDate;
        this.endDate = endDate;
        this.errorMessage = errorMessage;
    }

    public List<Row> getDeadlines() {
        return deadlines;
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