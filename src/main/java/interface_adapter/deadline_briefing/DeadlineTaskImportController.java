
package interface_adapter.deadline_briefing;

import use_case.deadline_briefing.DeadlineTaskImportInputBoundary;
import use_case.deadline_briefing.DeadlineTaskImportInputData;
import use_case.deadline_briefing.DeadlineTaskImportOutputBoundary;

import java.util.concurrent.Executor;

public final class DeadlineTaskImportController {

    private final DeadlineTaskImportInputBoundary interactor;
    private final Executor worker;
    private final DeadlineTaskImportOutputBoundary presenter;

    public DeadlineTaskImportController(
            DeadlineTaskImportInputBoundary interactor,
            Executor worker,
            DeadlineTaskImportOutputBoundary presenter) {

        this.interactor = interactor;
        this.worker = worker;
        this.presenter = presenter;
    }

    public void execute(DeadlineBriefingState.Row row) {

        if (row == null) {
            presenter.prepareFailView(
                    "Please select a calendar item.");
            return;
        }

        if (row.isAddedToTodo()) {
            presenter.prepareAlreadyExistsView(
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
                    presenter.prepareFailView(
                            "Unable to import task.");
                }
            });
        } catch (RuntimeException e) {
            presenter.prepareFailView(
                    "Unable to start task import.");
        }
    }
}
