
package interface_adapter.deadline_briefing;

import use_case.deadline_briefing.DeadlineBriefingInputBoundary;
import use_case.deadline_briefing.DeadlineBriefingInputData;
import use_case.deadline_briefing.DeadlineBriefingOutputBoundary;

import java.time.LocalDate;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

public final class DeadlineBriefingController {

    private final DeadlineBriefingInputBoundary interactor;
    private final Executor worker;
    private final DeadlineBriefingOutputBoundary output;

    public DeadlineBriefingController(
            DeadlineBriefingInputBoundary interactor,
            Executor worker,
            DeadlineBriefingOutputBoundary output) {

        this.interactor = interactor;
        this.worker = worker;
        this.output = output;
    }

    public void execute(long courseId,
                        LocalDate startDate,
                        LocalDate endDate) {

        DeadlineBriefingInputData inputData =
                new DeadlineBriefingInputData(
                        courseId, startDate, endDate
                );

        try {
            worker.execute(() -> {
                try {
                    interactor.execute(inputData);
                } catch (RuntimeException exception) {
                    output.prepareFailView(
                            "Unable to load deadlines."
                    );
                }
            });
        } catch (RejectedExecutionException exception) {
            output.prepareFailView(
                    "Unable to schedule deadline request."
            );
        }
    }
}
