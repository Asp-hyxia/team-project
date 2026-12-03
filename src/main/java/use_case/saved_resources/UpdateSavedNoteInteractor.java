package use_case.saved_resources;

/** Adds, edits, or clears the personal note on one saved resource. */
public final class UpdateSavedNoteInteractor implements UpdateSavedNoteInputBoundary {
    public static final int MAX_NOTE_LENGTH = 2000;

    private final SavedResourceGateway gateway;
    private final UpdateSavedNoteOutputBoundary presenter;

    public UpdateSavedNoteInteractor(SavedResourceGateway gateway, UpdateSavedNoteOutputBoundary presenter) {
        this.gateway = gateway;
        this.presenter = presenter;
    }

    @Override
    public void execute(UpdateSavedNoteInputData input) {
        if (input == null || input.getId() == null || input.getId().isBlank()) {
            presenter.present(UpdateSavedNoteOutputData.failure(null, "The saved resource ID is required."));
            return;
        }
        String id = input.getId();
        String note = input.getNote() == null ? "" : input.getNote().strip();
        if (note.length() > MAX_NOTE_LENGTH) {
            presenter.present(UpdateSavedNoteOutputData.failure(id,
                    "Notes can be at most " + MAX_NOTE_LENGTH + " characters."));
            return;
        }
        try {
            if (gateway.updateNote(id, note)) {
                presenter.present(UpdateSavedNoteOutputData.success(id, note,
                        note.isEmpty() ? "Note cleared." : "Note saved."));
            }
            else {
                presenter.present(UpdateSavedNoteOutputData.failure(id, "The saved resource could not be found."));
            }
        }
        catch (RuntimeException exception) {
            presenter.present(UpdateSavedNoteOutputData.failure(id, "The note could not be saved."));
        }
    }
}
