package interface_adapter.saved_resources;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import use_case.saved_resources.RemoveSavedResourceInputBoundary;
import use_case.saved_resources.RemoveSavedResourceOutputBoundary;
import use_case.saved_resources.RemoveSavedResourceOutputData;
import use_case.saved_resources.UpdateSavedNoteInputBoundary;
import use_case.saved_resources.UpdateSavedNoteInputData;
import use_case.saved_resources.UpdateSavedNoteOutputBoundary;
import use_case.saved_resources.UpdateSavedNoteOutputData;
import use_case.saved_resources.ViewSavedResourcesInputBoundary;
import use_case.saved_resources.ViewSavedResourcesInputData;
import use_case.saved_resources.ViewSavedResourcesOutputBoundary;
import use_case.saved_resources.ViewSavedResourcesOutputData;

/**
 * Runs UC4 Saved view actions off the Event Dispatch Thread.
 */
public final class SavedResourcesController {
    private final ViewSavedResourcesInputBoundary viewInteractor;
    private final RemoveSavedResourceInputBoundary removeInteractor;
    private final UpdateSavedNoteInputBoundary noteInteractor;
    private final Executor worker;
    private final ViewSavedResourcesOutputBoundary viewOutput;
    private final RemoveSavedResourceOutputBoundary removeOutput;
    private final UpdateSavedNoteOutputBoundary noteOutput;

    public SavedResourcesController(ViewSavedResourcesInputBoundary viewInteractor,
                                    RemoveSavedResourceInputBoundary removeInteractor,
                                    UpdateSavedNoteInputBoundary noteInteractor,
                                    Executor worker, ViewSavedResourcesOutputBoundary viewOutput,
                                    RemoveSavedResourceOutputBoundary removeOutput,
                                    UpdateSavedNoteOutputBoundary noteOutput) {
        this.viewInteractor = viewInteractor;
        this.removeInteractor = removeInteractor;
        this.noteInteractor = noteInteractor;
        this.worker = worker;
        this.viewOutput = viewOutput;
        this.removeOutput = removeOutput;
        this.noteOutput = noteOutput;
    }

    /**
     * Loads the saved resources whose titles match the query.
     *
     * @param query the title search text
     */
    public void search(String query) {
        submit(() -> viewInteractor.execute(new ViewSavedResourcesInputData(query)), () -> {
            viewOutput.present(ViewSavedResourcesOutputData.failure("Saved resources could not be loaded."));
        });
    }

    /**
     * Removes a saved resource.
     *
     * @param id the saved resource ID
     */
    public void remove(String id) {
        submit(() -> removeInteractor.execute(id), () -> {
            removeOutput.present(new RemoveSavedResourceOutputData(id, false,
                "The saved resource could not be removed."));
        });
    }

    /**
     * Replaces the note of a saved resource.
     *
     * @param id the saved resource ID
     * @param note the new note text
     */
    public void updateNote(String id, String note) {
        submit(() -> noteInteractor.execute(new UpdateSavedNoteInputData(id, note)), () -> {
            noteOutput.present(UpdateSavedNoteOutputData.failure(id, "The note could not be saved."));
        });
    }

    private void submit(Runnable task, Runnable rejected) {
        try {
            worker.execute(task);
        }
        catch (RejectedExecutionException exception) {
            rejected.run();
        }
    }
}
