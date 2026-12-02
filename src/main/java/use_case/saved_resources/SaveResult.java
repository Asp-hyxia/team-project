package use_case.saved_resources;

import entity.SavedResource;

public final class SaveResult {
    public final SavedResource resource;
    public final boolean alreadySaved;
    public final boolean successful;
    public final String message;

    /**
     * Successful result.
     *
     * @param resource saved or existing resource
     * @param alreadySaved true when the URL already existed
     */
    public SaveResult(SavedResource resource, boolean alreadySaved) {
        this.resource = resource;
        this.alreadySaved = alreadySaved;
        this.successful = true;
        this.message = alreadySaved
                ? "This resource is already saved."
                : "Resource saved.";
    }

    private SaveResult(String message) {
        this.resource = null;
        this.alreadySaved = false;
        this.successful = false;
        this.message = message;
    }

    public static SaveResult failure(String message) {
        return new SaveResult(
                message == null || message.isBlank()
                        ? "The resource could not be saved."
                        : message
        );
    }

    public boolean isSuccessful() {
        return successful;
    }

    public boolean isAlreadySaved() {
        return alreadySaved;
    }

    public SavedResource getResource() {
        return resource;
    }

    public String getMessage() {
        return message;
    }
}
