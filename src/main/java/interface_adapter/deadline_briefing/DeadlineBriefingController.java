
package interface_adapter.deadline_briefing;

import use_case.deadline_briefing.DeadlineBriefingInputBoundary;
import use_case.deadline_briefing.DeadlineBriefingInputData;
import use_case.deadline_briefing.DeadlineBriefingOutputBoundary;

import java.time.LocalDate;
import java.util.concurrent.Executor;

public class DeadlineBriefingController {

    private final DeadlineBriefingInputBoundary interactor;
    private final Executor worker;
    private final DeadlineBriefingOutputBoundary presenter;

    public DeadlineBriefingController(
            DeadlineBriefingInputBoundary interactor,
            Executor worker,
            DeadlineBriefingOutputBoundary presenter) {

        this.interactor = interactor;
        this.worker = worker;
        this.presenter = presenter;
    }

    public void execute(
            LocalDate startDate,
            LocalDate endDate) {

        DeadlineBriefingInputData inputData =
                new DeadlineBriefingInputData(
                        startDate,
                        endDate
                );

        try {
            worker.execute(() -> {
                try {
                    interactor.execute(inputData);
                } catch (RuntimeException e) {
                    presenter.prepareFailView(
                            "Unable to load calendar items.");
                }
            });
        } catch (RuntimeException e) {
            presenter.prepareFailView(
                    "Unable to start calendar loading.");
        }
    }
}
