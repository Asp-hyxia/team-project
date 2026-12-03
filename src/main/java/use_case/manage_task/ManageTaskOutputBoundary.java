
package use_case.manage_task;

/**
 * Output boundary for UC1.
 */
public interface ManageTaskOutputBoundary {

    enum Failure {
        INVALID_INPUT,
        TASK_NOT_FOUND,
        STORAGE_ERROR
    }

    void present(ManageTaskOutputData output);

    void presentFailure(Failure reason);
}
