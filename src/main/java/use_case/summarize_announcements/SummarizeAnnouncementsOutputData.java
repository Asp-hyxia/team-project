package use_case.summarize_announcements;

import entity.Announcement;
import java.time.Instant;
import java.util.Objects;
import use_case.academic_analysis.AnnouncementAnalysis;

/** Analysis of the selected announcement and when it was produced. */
public final class SummarizeAnnouncementsOutputData {
    public final Announcement announcement;
    public final AnnouncementAnalysis.Result analysis;
    public final Instant retrievedAt;

    public SummarizeAnnouncementsOutputData(Announcement announcement,
            AnnouncementAnalysis.Result analysis, Instant retrievedAt) {
        this.announcement = Objects.requireNonNull(announcement);
        this.analysis = Objects.requireNonNull(analysis);
        this.retrievedAt = Objects.requireNonNull(retrievedAt);
    }
}
