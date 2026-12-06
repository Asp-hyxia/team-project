
package use_case.deadline_briefing;

import use_case.manage_task.TaskHandoffInputBoundary;
import use_case.manage_task.TaskImportRequest;
import use_case.manage_task.TaskImportResult;

public final class DeadlineTaskImportInteractor
        implements DeadlineTaskImportInputBoundary {

    private final TaskHandoffInputBoundary taskHandoff;
    private final DeadlineTaskImportOutputBoundary presenter;

    public DeadlineTaskImportInteractor(
            TaskHandoffInputBoundary taskHandoff,
            DeadlineTaskImportOutputBoundary presenter) {

        this.taskHandoff = taskHandoff;
        this.presenter = presenter;
    }

    @Override
    public void execute(DeadlineTaskImportInputData inputData) {

        if (inputData == null
                || inputData.getTitle() == null
                || inputData.getTitle().isBlank()
                || inputData.getDeadlineId() == null
                || inputData.getDeadlineId().isBlank()) {

            presenter.prepareFailView("Invalid deadline.");
            return;
        }

        if ((inputData.getDueDate() == null)
                == (inputData.getDueAt() == null)) {

            presenter.prepareFailView("Invalid due date.");
            return;
        }

        String importKey =
                "uc6:" + inputData.getDeadlineId();

        TaskImportRequest request = new TaskImportRequest(
                inputData.getTitle(),
                inputData.getDueDate(),
                inputData.getDueAt(),
                inputData.getSourceUrl(),
                importKey,
                inputData.getDeadlineId(),
                inputData.getCourseCode()
        );

        TaskImportResult result;

        try {
            result = taskHandoff.importTask(request);
        } catch (RuntimeException e) {
            presenter.prepareFailView("Unable to import task.");
            return;
        }

        switch (result.getStatus()) {

            case CREATED:
                presenter.prepareSuccessView(
                        result.getTaskId());
                break;

            case ALREADY_EXISTS:
                presenter.prepareAlreadyExistsView(
                        result.getTaskId());
                break;

            case FAILED:
                presenter.prepareFailView(
                        "Unable to add task to To Do.");
                break;
        }
    }
}
