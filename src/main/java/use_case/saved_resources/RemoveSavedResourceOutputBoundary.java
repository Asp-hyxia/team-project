package use_case.saved_resources;

public interface RemoveSavedResourceOutputBoundary {
    /**
     * Presents the result of a remove request.
     *
     * @param output the result to show to the user
     */
    void present(RemoveSavedResourceOutputData output);
}
