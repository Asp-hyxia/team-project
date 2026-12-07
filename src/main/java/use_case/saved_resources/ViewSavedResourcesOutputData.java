package use_case.saved_resources;

import java.util.List;
import java.util.Objects;

/**
 * Result of listing saved resources.
 */
public final class ViewSavedResourcesOutputData {
    private static final String DEFAULT_FAILURE = "Saved resources could not be loaded.";

    private final List<SavedResourceItem> resources;
    private final boolean successful;
    private final String message;

    public ViewSavedResourcesOutputData(List<SavedResourceItem> resources, boolean successful, String message) {
        this.resources = List.copyOf(Objects.requireNonNullElse(resources, List.of()));
        this.successful = successful;
        this.message = message;
    }

    /**
     * Creates a failed result with no resources.
     *
     * @param message the error to show, or null/blank for a default message
     * @return the failure output data
     */
    public static ViewSavedResourcesOutputData failure(String message) {
        String text = DEFAULT_FAILURE;
        if (message != null && !message.isBlank()) {
            text = message;
        }
        return new ViewSavedResourcesOutputData(List.of(), false, text);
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
