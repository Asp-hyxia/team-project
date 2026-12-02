package use_case.saved_resources;

import entity.SavedResource;
import java.util.List;

public final class ViewSavedResourcesOutputData {
    private final List<SavedResource> resources;
    private final boolean successful;
    private final String message;

    public ViewSavedResourcesOutputData(
            List<SavedResource> resources,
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

    public List<SavedResource> getResources() {
        return resources;
    }

    public boolean isSuccessful() {
        return successful;
    }

    public String getMessage() {
        return message;
    }
}
