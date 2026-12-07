package use_case.saved_resources;

import java.util.Objects;

/**
 * Title search text for listing saved resources.
 */
public final class ViewSavedResourcesInputData {
    private final String query;

    public ViewSavedResourcesInputData(String query) {
        this.query = Objects.requireNonNullElse(query, "").strip();
    }

    public String getQuery() {
        return query;
    }
}
