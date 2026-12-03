package use_case.deadline_briefing;

import entity.AcademicDeadline;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class DeadlineBriefingOutputData {

    public static final class DeadlineData {

        public final long id;
        public final String title;
        public final Instant dueAt;
        public final URI sourceUrl;

        public DeadlineData(long id,
                            String title,
                            Instant dueAt,
                            URI sourceUrl) {
            this.id = id;
            this.title = title;
            this.dueAt = dueAt;
            this.sourceUrl = sourceUrl;
        }
    }

    private final List<DeadlineData> deadlines;
    private final LocalDate startDate;
    private final LocalDate endDate;

    public DeadlineBriefingOutputData(
            List<AcademicDeadline> deadlines,
            LocalDate startDate,
            LocalDate endDate) {

        List<DeadlineData> converted = new ArrayList<>();

        for (AcademicDeadline deadline : deadlines) {
            converted.add(new DeadlineData(
                    deadline.getId(),
                    deadline.getTitle(),
                    deadline.getDueAt(),
                    deadline.getSourceUrl()
            ));
        }

        this.deadlines = List.copyOf(converted);
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public List<DeadlineData> getDeadlines() {
        return deadlines;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }
}