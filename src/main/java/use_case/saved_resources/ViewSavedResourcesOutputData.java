package use_case.saved_resources;

import java.util.List;

public final class ViewSavedResourcesOutputData {
    private final List<SavedResourceItem> resources;
    private final boolean successful;
    private final String message;

    public ViewSavedResourcesOutputData(
            List<SavedResourceItem> resources,
            boolean successful,
            String message) {

        this.resources = resources == null
                ? List.of()
                : List.copyOf(resources);

        this.successful = successful;
        this.message = message;
    }

    public static ViewSavedResourcesOutputData failure(String message) {
        return new ViewSavedResourcesOutputData(
                List.of(),
                false,
                message == null || message.isBlank()
                        ? "Saved resources could not be loaded."
                        : message
        );
    }

    public List<SavedResourceItem> getResources() {
        return resources;
    }

    public boolean isSuccessful() {
        return successful;
    }

    public String getMessage() {
        return message;
    }
}
