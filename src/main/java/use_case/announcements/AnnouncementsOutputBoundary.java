package use_case.announcements;

/** Tells the presentation layer what to show for the announcement listing. */
public interface AnnouncementsOutputBoundary {
    void presentLoading();

    void present(AnnouncementsOutputData output);

    void presentFailure(AnnouncementsException.Code code);
}
