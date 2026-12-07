package use_case.saved_resources;

public final class UpdateSavedNoteInputData {
    private final String id;
    private final String note;

    public UpdateSavedNoteInputData(String id, String note) {
        this.id = id;
        this.note = note;
    }

    public String getId() {
        return id;
    }

    public String getNote() {
        return note;
    }
}
