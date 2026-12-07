package use_case.saved_resources;

/**
 * Output boundary for the result of listing saved resources.
 */
public interface ViewSavedResourcesOutputBoundary {
    /**
     * Shows the listed saved resources or the failure.
     *
     * @param output the listing result
     */
    void present(ViewSavedResourcesOutputData output);
}
