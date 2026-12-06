package use_case.summarize_announcements;

import entity.Announcement;

/** The single announcement selected by the student for UC5 analysis. */
public final class SummarizeAnnouncementsInputData {
    public final Announcement announcement;

    public SummarizeAnnouncementsInputData(Announcement announcement) {
        this.announcement = announcement;
    }
}
