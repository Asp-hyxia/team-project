package use_case.saved_resources;

public interface RemoveSavedResourceInputBoundary {
    /**
     * Removes the saved resource with the given ID.
     *
     * @param id the ID of the saved resource to remove
     */
    void execute(String id);
}
