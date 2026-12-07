package use_case.saved_resources;

/**
 * Output boundary for the result of updating a note.
 */
public interface UpdateSavedNoteOutputBoundary {
    /**
     * Shows the result of updating a note.
     *
     * @param output the update result
     */
    void present(UpdateSavedNoteOutputData output);
}
