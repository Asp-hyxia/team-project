
package use_case.deadline_briefing;

public interface DeadlineTaskImportOutputBoundary {

    void prepareSuccessView(String taskId);

    void prepareAlreadyExistsView(String taskId);

    void prepareFailView(String errorMessage);
}
