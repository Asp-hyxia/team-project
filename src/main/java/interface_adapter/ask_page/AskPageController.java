package interface_adapter.ask_page;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import use_case.ask_page.AskPageException;
import use_case.ask_page.AskPageInputBoundary;
import use_case.ask_page.AskPageInputData;

/** Runs service work off the UI thread and reports scheduling/execution failures. */
public final class AskPageController {
    private final AskPageInputBoundary interactor;
    private final Executor worker;
    private final Consumer<AskPageException.Code> onFailure;
    private final AtomicBoolean running = new AtomicBoolean();

    public AskPageController(AskPageInputBoundary interactor, Executor worker, Consumer<AskPageException.Code> onFailure) {
        this.interactor = interactor;
        this.worker = worker;
        this.onFailure = onFailure;
    }

    public void ask(long courseId, String slug, String question) {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        final AskPageInputData input = new AskPageInputData(courseId, slug, question);
        try {
            worker.execute(() -> {
                try {
                    interactor.execute(input);
                }
                catch (RuntimeException exception) {
                    onFailure.accept(AskPageException.Code.UNEXPECTED_FAILURE);
                }
                finally {
                    running.set(false);
                }
            });
        }
        catch (RejectedExecutionException exception) {
            running.set(false);
            onFailure.accept(AskPageException.Code.SERVICE_BUSY);
        }
    }
}
