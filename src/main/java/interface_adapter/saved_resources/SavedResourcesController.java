package interface_adapter.saved_resources;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import use_case.saved_resources.RemoveSavedResourceInputBoundary;
import use_case.saved_resources.RemoveSavedResourceOutputBoundary;
import use_case.saved_resources.RemoveSavedResourceOutputData;
import use_case.saved_resources.ViewSavedResourcesInputBoundary;
import use_case.saved_resources.ViewSavedResourcesOutputBoundary;
import use_case.saved_resources.ViewSavedResourcesOutputData;

public final class SavedResourcesController {

    private final ViewSavedResourcesInputBoundary viewInteractor;
    private final RemoveSavedResourceInputBoundary removeInteractor;
    private final Executor worker;
    private final ViewSavedResourcesOutputBoundary viewOutput;
    private final RemoveSavedResourceOutputBoundary removeOutput;

    public SavedResourcesController(
            ViewSavedResourcesInputBoundary viewInteractor,
            RemoveSavedResourceInputBoundary removeInteractor,
            Executor worker,
            ViewSavedResourcesOutputBoundary viewOutput,
            RemoveSavedResourceOutputBoundary removeOutput) {

        this.viewInteractor = viewInteractor;
        this.removeInteractor = removeInteractor;
        this.worker = worker;
        this.viewOutput = viewOutput;
        this.removeOutput = removeOutput;
    }

    public void refresh() {
        try {
            worker.execute(viewInteractor::execute);
        }
        catch (RejectedExecutionException exception) {
            viewOutput.present(ViewSavedResourcesOutputData.failure(
                    "Saved resources could not be loaded."
            ));
        }
    }

    public void remove(String id) {
        try {
            worker.execute(() -> {
                boolean removed = removeInteractor.execute(id);

                /*
                 * Reload only after a successful removal.
                 * Otherwise, preserve the failure message presented above.
                 */
                if (removed) {
                    viewInteractor.execute();
                }
            });
        }
        catch (RejectedExecutionException exception) {
            removeOutput.present(new RemoveSavedResourceOutputData(
                    false,
                    "The saved resource could not be removed."
            ));
        }
    }
}
