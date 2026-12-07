package use_case.saved_resources;

public final class RemoveSavedResourceOutputData {
    private final String id;
    private final boolean successful;
    private final String message;

    public RemoveSavedResourceOutputData(String id, boolean successful, String message) {
        this.id = id;
        this.successful = successful;
        this.message = message;
    }

    public String getId() {
        return id;
    }

    public boolean isSuccessful() {
        return successful;
    }

    public String getMessage() {
        return message;
    }
}
