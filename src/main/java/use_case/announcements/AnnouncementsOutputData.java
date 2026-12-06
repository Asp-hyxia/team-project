package use_case.announcements;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** Announcements loaded for the requested course, already reduced to plain text. */
public final class AnnouncementsOutputData {
    public final List<AnnouncementSummary> announcements;

    public AnnouncementsOutputData(List<AnnouncementSummary> announcements) {
        this.announcements = List.copyOf(Objects.requireNonNull(announcements));
    }

    /** Entity-free row handed to the presentation layer. */
    public static final class AnnouncementSummary {
        public final String title;
        public final String url;
        public final Instant postedAt;
        public final String plainText;

        public AnnouncementSummary(String title, String url, Instant postedAt, String plainText) {
            this.title = Objects.requireNonNull(title);
            this.url = Objects.requireNonNull(url);
            this.postedAt = Objects.requireNonNull(postedAt);
            this.plainText = Objects.requireNonNull(plainText);
        }
    }
}
