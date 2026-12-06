
package interface_adapter.deadline_briefing;

import use_case.deadline_briefing.DeadlineTaskImportInputBoundary;
import use_case.deadline_briefing.DeadlineTaskImportInputData;
import java.util.function.Consumer;

import java.util.concurrent.Executor;

public final class DeadlineTaskImportController {

    private final DeadlineTaskImportInputBoundary interactor;
    private final Executor worker;
    private final Consumer<String> errorHandler;
    private final Consumer<String> alreadyExistsHandler;

    public DeadlineTaskImportController(
            DeadlineTaskImportInputBoundary interactor,
            Executor worker,
            Consumer<String> errorHandler,
            Consumer<String> alreadyExistsHandler) {

        this.interactor = interactor;
        this.worker = worker;
        this.errorHandler = errorHandler;
        this.alreadyExistsHandler = alreadyExistsHandler;
    }

    public void execute(DeadlineBriefingState.Row row) {

        if (row == null) {
            errorHandler.accept(
                    "Please select a calendar item.");
            return;
        }

        if (row.isAddedToTodo()) {
            alreadyExistsHandler.accept(
                    row.getTaskId());
            return;
        }

        DeadlineTaskImportInputData inputData =
                new DeadlineTaskImportInputData(
                        row.getTitle(),
                        row.getCourseCode(),
                        row.getDueDate(),
                        row.getDueAt(),
                        row.getSourceUrl(),
                        row.getDeadlineId()
                );

        try {
            worker.execute(() -> {
                try {
                    interactor.execute(inputData);
                } catch (RuntimeException e) {
                    errorHandler.accept(
                            "Unable to import task.");
                }
            });
        } catch (RuntimeException e) {
            errorHandler.accept(
                    "Unable to start task import.");
        }
    }
}
