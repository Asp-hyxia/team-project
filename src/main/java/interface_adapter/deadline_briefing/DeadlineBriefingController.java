package interface_adapter.deadline_briefing;

import java.time.LocalDate;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

import use_case.deadline_briefing.DeadlineBriefingInputBoundary;
import use_case.deadline_briefing.DeadlineBriefingInputData;

public class DeadlineBriefingController {

    private final DeadlineBriefingInputBoundary interactor;
    private final Executor worker;
    private final Consumer<String> errorHandler;

    public DeadlineBriefingController(
            DeadlineBriefingInputBoundary interactor,
            Executor worker,
            Consumer<String> errorHandler) {

        this.interactor = interactor;
        this.worker = worker;
        this.errorHandler = errorHandler;
    }

    public void execute(
            LocalDate startDate,
            LocalDate endDate) {

        execute(startDate, endDate, false);
    }

    public void generateWithAi(
            LocalDate startDate,
            LocalDate endDate) {

        execute(startDate, endDate, true);
    }

    private void execute(
            LocalDate startDate,
            LocalDate endDate,
            boolean generateWithAi) {

        final DeadlineBriefingInputData inputData =
                new DeadlineBriefingInputData(
                        startDate,
                        endDate,
                        generateWithAi
                );

        try {
            worker.execute(() -> {
                try {
                    interactor.execute(inputData);
                }
                catch (RuntimeException exception) {
                    errorHandler.accept(
                            "Unable to load calendar items."
                    );
                }
            });

        }
        catch (RuntimeException exception) {
            errorHandler.accept(
                    "Unable to start calendar loading."
            );
        }
    }
}