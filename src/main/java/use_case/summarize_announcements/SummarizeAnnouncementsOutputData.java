package use_case.summarize_announcements;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** Analysis of the selected announcement as entity-free data for the presentation layer. */
public final class SummarizeAnnouncementsOutputData {
    private final String announcementTitle;
    private final String announcementUrl;
    private final Instant postedAt;
    private final Instant retrievedAt;
    private final String summary;
    private final List<Candidate> candidates;

    public SummarizeAnnouncementsOutputData(String announcementTitle, String announcementUrl, Instant postedAt,
            Instant retrievedAt, String summary, List<Candidate> candidates) {
        this.announcementTitle = Objects.requireNonNull(announcementTitle);
        this.announcementUrl = Objects.requireNonNull(announcementUrl);
        this.postedAt = Objects.requireNonNull(postedAt);
        this.retrievedAt = Objects.requireNonNull(retrievedAt);
        this.summary = Objects.requireNonNull(summary);
        this.candidates = List.copyOf(candidates);
    }

    public String getAnnouncementTitle() {
        return announcementTitle;
    }

    public String getAnnouncementUrl() {
        return announcementUrl;
    }

    public Instant getPostedAt() {
        return postedAt;
    }

    public Instant getRetrievedAt() {
        return retrievedAt;
    }

    public String getSummary() {
        return summary;
    }

    public List<Candidate> getCandidates() {
        return candidates;
    }

    /** One dated suggestion with its display text and the values an import needs. */
    public static final class Candidate {
        private final String title;
        private final String due;
        private final String evidence;
        private final LocalDate dueDate;
        private final Instant dueAt;

        public Candidate(String title, String due, String evidence, LocalDate dueDate, Instant dueAt) {
            this.title = Objects.requireNonNull(title);
            this.due = Objects.requireNonNull(due);
            this.evidence = Objects.requireNonNull(evidence);
            this.dueDate = dueDate;
            this.dueAt = dueAt;
        }

        public String getTitle() {
            return title;
        }

        public String getDue() {
            return due;
        }

        public String getEvidence() {
            return evidence;
        }

        public LocalDate getDueDate() {
            return dueDate;
        }

        public Instant getDueAt() {
            return dueAt;
        }
    }
}
