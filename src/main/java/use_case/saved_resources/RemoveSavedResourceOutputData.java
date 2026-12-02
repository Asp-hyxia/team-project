package use_case.saved_resources;

public final class RemoveSavedResourceOutputData {
    private final boolean successful;
    private final String message;

    public RemoveSavedResourceOutputData(
            boolean successful,
            String message) {
        this.successful = successful;
        this.message = message;
    }

    public boolean isSuccessful() {
        return successful;
    }

    public String getMessage() {
        return message;
    }
}
