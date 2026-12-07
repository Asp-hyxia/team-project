package use_case.summarize_announcements;

/** The announcement selected by the student, identified by its Canvas source URL. */
public final class SummarizeAnnouncementsInputData {
    private final String announcementUrl;

    public SummarizeAnnouncementsInputData(String announcementUrl) {
        this.announcementUrl = announcementUrl;
    }

    public String getAnnouncementUrl() {
        return announcementUrl;
    }
}
