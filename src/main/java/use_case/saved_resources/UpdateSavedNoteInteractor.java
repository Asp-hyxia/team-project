package use_case.saved_resources;

/**
 * Adds, edits, or clears the personal note on one saved resource.
 */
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
        }
        else {
            final String id = input.getId();
            final String note = normalizeNote(input.getNote());
            if (note.length() > MAX_NOTE_LENGTH) {
                presenter.present(UpdateSavedNoteOutputData.failure(id,
                    "Notes can be at most " + MAX_NOTE_LENGTH + " characters."));
            }
            else {
                presenter.present(save(id, note));
            }
        }
    }

    private UpdateSavedNoteOutputData save(String id, String note) {
        UpdateSavedNoteOutputData output;
        try {
            if (gateway.updateNote(id, note)) {
                output = UpdateSavedNoteOutputData.success(id, note, successMessage(note));
            }
            else {
                output = UpdateSavedNoteOutputData.failure(id, "The saved resource could not be found.");
            }
        }
        catch (RuntimeException exception) {
            output = UpdateSavedNoteOutputData.failure(id, "The note could not be saved.");
        }
        return output;
    }

    private static String normalizeNote(String note) {
        String result = "";
        if (note != null) {
            result = note.strip();
        }
        return result;
    }

    private static String successMessage(String note) {
        String message = "Note saved.";
        if (note.isEmpty()) {
            message = "Note cleared.";
        }
        return message;
    }
}
