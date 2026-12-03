package use_case.deadline_briefing;

public interface DeadlineBriefingOutputBoundary {
    void prepareSuccessView(DeadlineBriefingOutputData outputData);

    void prepareFailView(String errorMessage);
}
