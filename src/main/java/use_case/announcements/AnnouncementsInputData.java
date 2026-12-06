package use_case.announcements;

/** The course whose announcements the student selected. */
public final class AnnouncementsInputData {
    public final long courseId;

    public AnnouncementsInputData(long courseId) {
        this.courseId = courseId;
    }
}
