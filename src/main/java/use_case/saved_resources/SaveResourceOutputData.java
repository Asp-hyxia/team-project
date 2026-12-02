package use_case.saved_resources;

import entity.SavedResource;

public final class SaveResourceOutputData {
    public final SavedResource resource;
    public final boolean alreadySaved;
    public final boolean successful;
    public final String message;

    public SaveResourceOutputData(SaveResult result) {
        this.resource = result.getResource();
        this.alreadySaved = result.isAlreadySaved();
        this.successful = result.isSuccessful();
        this.message = result.getMessage();
    }

    public static SaveResourceOutputData failure(String message) {
        return new SaveResourceOutputData(
                SaveResult.failure(message)
        );
    }
}