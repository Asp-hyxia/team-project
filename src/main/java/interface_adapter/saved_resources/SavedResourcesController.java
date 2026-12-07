package interface_adapter.saved_resources;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

import use_case.saved_resources.RemoveSavedResourceInputBoundary;
import use_case.saved_resources.UpdateSavedNoteInputBoundary;
import use_case.saved_resources.UpdateSavedNoteInputData;
import use_case.saved_resources.ViewSavedResourcesInputBoundary;
import use_case.saved_resources.ViewSavedResourcesInputData;

/**
 * Runs UC4 Saved view actions off the Event Dispatch Thread.
 */
public final class SavedResourcesController {
    private final ViewSavedResourcesInputBoundary viewInteractor;
    private final RemoveSavedResourceInputBoundary removeInteractor;
    private final UpdateSavedNoteInputBoundary noteInteractor;
    private final Executor worker;
    private final Runnable onSearchRejected;
    private final Consumer<String> onRemoveRejected;
    private final Consumer<String> onNoteRejected;

    public SavedResourcesController(ViewSavedResourcesInputBoundary viewInteractor,
                                    RemoveSavedResourceInputBoundary removeInteractor,
                                    UpdateSavedNoteInputBoundary noteInteractor,
                                    Executor worker, Runnable onSearchRejected,
                                    Consumer<String> onRemoveRejected,
                                    Consumer<String> onNoteRejected) {
        this.viewInteractor = viewInteractor;
        this.removeInteractor = removeInteractor;
        this.noteInteractor = noteInteractor;
        this.worker = worker;
        this.onSearchRejected = onSearchRejected;
        this.onRemoveRejected = onRemoveRejected;
        this.onNoteRejected = onNoteRejected;
    }

    /**
     * Loads the saved resources whose titles match the query.
     *
     * @param query the title search text
     */
    public void search(String query) {
        submit(() -> viewInteractor.execute(new ViewSavedResourcesInputData(query)), onSearchRejected);
    }

    /**
     * Removes a saved resource.
     *
     * @param id the saved resource ID
     */
    public void remove(String id) {
        submit(() -> removeInteractor.execute(id), () -> onRemoveRejected.accept(id));
    }

    /**
     * Replaces the note of a saved resource.
     *
     * @param id the saved resource ID
     * @param note the new note text
     */
    public void updateNote(String id, String note) {
        submit(() -> noteInteractor.execute(new UpdateSavedNoteInputData(id, note)), () -> onNoteRejected.accept(id));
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
