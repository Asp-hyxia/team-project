package use_case.announcements;

/** Entry point for loading one course's announcements. */
public interface AnnouncementsInputBoundary {
    void execute(AnnouncementsInputData input);
}
