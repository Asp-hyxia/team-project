package interface_adapter.find_resources;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

import use_case.find_resources.DiscoveryException;
import use_case.find_resources.FindResourcesInputBoundary;
import use_case.find_resources.FindResourcesInputData;

/** Scheduling is injected; this controller has no Swing or concrete gateway dependency. */
public final class FindResourcesController {
    private final FindResourcesInputBoundary interactor;
    private final Executor worker;
    private final Consumer<DiscoveryException.Code> onFailure;

    public FindResourcesController(FindResourcesInputBoundary interactor, Executor worker) {
        this(interactor, worker, null);
    }

    public FindResourcesController(FindResourcesInputBoundary interactor, Executor worker,
            Consumer<DiscoveryException.Code> onFailure) {
        this.interactor = interactor; this.worker = worker; this.onFailure = onFailure;
    }

    public void search(Long courseId, String query) {
        final FindResourcesInputData input = new FindResourcesInputData(courseId, query);
        try {
            worker.execute(() -> {
                try {
                    interactor.execute(input);
                }
                catch (RuntimeException exception) {
                    reportFailure(exception);
                }
            });
        }
        catch (RejectedExecutionException exception) {
            reportFailure(exception);
        }
    }

    private void reportFailure(RuntimeException exception) {
        if (onFailure == null) {
            throw exception;
        }
        onFailure.accept(DiscoveryException.Code.UNAVAILABLE);
    }
}
