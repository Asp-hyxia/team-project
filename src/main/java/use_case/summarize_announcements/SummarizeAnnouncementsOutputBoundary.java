package use_case.summarize_announcements;

/** Receives the result of analyzing one announcement. */
public interface SummarizeAnnouncementsOutputBoundary {
    /**
     * Presents the successful analysis.
     *
     * @param output the analysis result
     */
    void present(SummarizeAnnouncementsOutputData output);

    /**
     * Presents the failure for the requested announcement.
     *
     * @param code the failure code
     */
    void presentFailure(SummarizeAnnouncementsException.Code code);
}
