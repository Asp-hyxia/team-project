package use_case.saved_resources;

import entity.SavedResource;

public final class SaveResourceOutputData {
    private final SavedResource resource;
    private final boolean alreadySaved;
    private final boolean successful;
    private final String message;

    public SaveResourceOutputData(SaveResult result) {
        this.resource = result.getResource();
        this.alreadySaved = result.isAlreadySaved();
        this.successful = result.isSuccessful();
        this.message = result.getMessage();
    }

    /**
     * Creates output data for a failed save.
     *
     * @param message the reason the save failed; a default is used when blank
     * @return output data describing the failure
     */
    public static SaveResourceOutputData failure(String message) {
        return new SaveResourceOutputData(SaveResult.failure(message));
    }

    public SavedResource getResource() {
        return resource;
    }

    public boolean isAlreadySaved() {
        return alreadySaved;
    }

    public boolean isSuccessful() {
        return successful;
    }

    public String getMessage() {
        return message;
    }
}
