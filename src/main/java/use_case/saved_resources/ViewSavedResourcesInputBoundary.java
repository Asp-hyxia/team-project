package use_case.saved_resources;

/**
 * Input boundary for listing saved resources.
 */
public interface ViewSavedResourcesInputBoundary {
    /**
     * Lists saved resources whose titles match the query.
     *
     * @param input the title search text
     */
    void execute(ViewSavedResourcesInputData input);
}
