package use_case.saved_resources;

public final class ViewSavedResourcesInputData {
    private final String query;

    public ViewSavedResourcesInputData(String query) {
        this.query = query == null ? "" : query.strip();
    }

    public String getQuery() {
        return query;
    }
}
