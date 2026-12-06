package interface_adapter.summarize_announcements;

import use_case.import_tasks.ImportTasksOutputBoundary;

/** Narrow callback for failures the Controller detects before the import use case can run. */
@FunctionalInterface
public interface ImportTasksErrorCallback {
    void present(ImportTasksOutputBoundary.Failure failure);
}
