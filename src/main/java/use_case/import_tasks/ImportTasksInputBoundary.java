package use_case.import_tasks;

/** Entry point for importing selected UC5 suggestions into UC1's To-Do list. */
public interface ImportTasksInputBoundary {
    void execute(ImportTasksInputData input);
}
