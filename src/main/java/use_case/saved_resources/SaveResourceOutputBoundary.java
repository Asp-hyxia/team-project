package use_case.saved_resources;

public interface SaveResourceOutputBoundary {
    /**
     * Presents the result of a save request.
     *
     * @param output the result to show to the user
     */
    void present(SaveResourceOutputData output);
}
