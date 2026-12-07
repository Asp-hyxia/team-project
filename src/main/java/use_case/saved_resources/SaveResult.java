package use_case.saved_resources;

import entity.SavedResource;

public final class SaveResult {
    private final SavedResource resource;
    private final boolean alreadySaved;
    private final boolean successful;
    private final String message;

    /**
     * Successful result.
     *
     * @param resource     saved or existing resource
     * @param alreadySaved true when the URL already existed
     */
    public SaveResult(SavedResource resource, boolean alreadySaved) {
        this.resource = resource;
        this.alreadySaved = alreadySaved;
        this.successful = true;
        if (alreadySaved) {
            this.message = "This resource is already saved.";
        }
        else {
            this.message = "Resource saved.";
        }
    }

    private SaveResult(String message) {
        this.resource = null;
        this.alreadySaved = false;
        this.successful = false;
        this.message = message;
    }

    /**
     * Creates a failed result.
     *
     * @param message the reason the save failed; a default is used when blank
     * @return a failed save result
     */
    public static SaveResult failure(String message) {
        final String text;
        if (message == null || message.isBlank()) {
            text = "The resource could not be saved.";
        }
        else {
            text = message;
        }
        return new SaveResult(text);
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
