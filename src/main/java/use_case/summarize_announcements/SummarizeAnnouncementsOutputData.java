package use_case.summarize_announcements;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** Analysis of the selected announcement as entity-free data for the presentation layer. */
public final class SummarizeAnnouncementsOutputData {
    public final String announcementTitle;
    public final String announcementUrl;
    public final Instant postedAt;
    public final Instant retrievedAt;
    public final String summary;
    public final List<Candidate> candidates;

    public SummarizeAnnouncementsOutputData(String announcementTitle, String announcementUrl, Instant postedAt,
            Instant retrievedAt, String summary, List<Candidate> candidates) {
        this.announcementTitle = Objects.requireNonNull(announcementTitle);
        this.announcementUrl = Objects.requireNonNull(announcementUrl);
        this.postedAt = Objects.requireNonNull(postedAt);
        this.retrievedAt = Objects.requireNonNull(retrievedAt);
        this.summary = Objects.requireNonNull(summary);
        this.candidates = List.copyOf(candidates);
    }

    /** One dated suggestion with its display text and the values an import needs. */
    public static final class Candidate {
        public final String title;
        public final String due;
        public final String evidence;
        public final LocalDate dueDate;
        public final Instant dueAt;

        public Candidate(String title, String due, String evidence, LocalDate dueDate, Instant dueAt) {
            this.title = Objects.requireNonNull(title);
            this.due = Objects.requireNonNull(due);
            this.evidence = Objects.requireNonNull(evidence);
            this.dueDate = dueDate;
            this.dueAt = dueAt;
        }
    }
}
