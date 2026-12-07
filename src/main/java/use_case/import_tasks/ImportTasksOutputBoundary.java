package use_case.import_tasks;

/** Tells the presentation layer what to show after an import request. */
public interface ImportTasksOutputBoundary {
    void present(ImportTasksOutputData output);

    void presentFailure(Failure failure);

    enum Failure {
        INVALID_INPUT, SERVICE_BUSY, UNEXPECTED_FAILURE
    }
}
