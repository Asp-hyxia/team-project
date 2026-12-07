package use_case.saved_resources;

public final class UpdateSavedNoteOutputData {
    private final String id;
    private final String note;
    private final boolean successful;
    private final String message;

    private UpdateSavedNoteOutputData(String id, String note, boolean successful, String message) {
        this.id = id;
        this.note = note;
        this.successful = successful;
        this.message = message;
    }

    /**
     * Creates a successful result.
     *
     * @param id the saved resource ID
     * @param note the note that was stored
     * @param message the message to show the user
     * @return the success output data
     */
    public static UpdateSavedNoteOutputData success(String id, String note, String message) {
        return new UpdateSavedNoteOutputData(id, note, true, message);
    }

    /**
     * Creates a failed result.
     *
     * @param id the saved resource ID, or null if it was missing
     * @param message the error to show the user
     * @return the failure output data
     */
    public static UpdateSavedNoteOutputData failure(String id, String message) {
        return new UpdateSavedNoteOutputData(id, null, false, message);
    }

    public String getId() {
        return id;
    }

    public String getNote() {
        return note;
    }

    public boolean isSuccessful() {
        return successful;
    }

    public String getMessage() {
        return message;
    }
}
