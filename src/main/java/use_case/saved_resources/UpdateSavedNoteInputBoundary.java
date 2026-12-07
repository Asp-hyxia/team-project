package use_case.saved_resources;

/**
 * Input boundary for adding, editing, or clearing a saved resource's note.
 */
public interface UpdateSavedNoteInputBoundary {
    /**
     * Updates the note described by the input.
     *
     * @param input the saved resource ID and the new note
     */
    void execute(UpdateSavedNoteInputData input);
}
