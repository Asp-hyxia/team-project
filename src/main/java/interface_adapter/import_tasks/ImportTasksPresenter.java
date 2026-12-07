package interface_adapter.import_tasks;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import use_case.import_tasks.ImportTasksOutputBoundary;
import use_case.import_tasks.ImportTasksOutputData;

/** Maps the import use case outcomes to the view model. */
public final class ImportTasksPresenter implements ImportTasksOutputBoundary {
    private final ImportTasksViewModel model;

    public ImportTasksPresenter(ImportTasksViewModel model) {
        this.model = Objects.requireNonNull(model);
    }

    public void schedulingRejected() {
        presentFailure(Failure.SERVICE_BUSY);
    }

    @Override
    public void present(ImportTasksOutputData output) {
        final List<ImportTasksViewModel.Outcome> outcomes = output.outcomes.stream()
                .map(outcome -> {
                    return new ImportTasksViewModel.Outcome(
                            outcome.announcementUrl, outcome.title, outcome.due,
                            outcome.dueDate, outcome.dueAt, status(outcome.status));
                })
                .collect(Collectors.toList());
        final int created = count(output, ImportTasksOutputData.Status.CREATED);
        final int existing = count(output, ImportTasksOutputData.Status.ALREADY_EXISTS);
        final int failed = count(output, ImportTasksOutputData.Status.FAILED);
        model.setState(new ImportTasksViewModel.State(
                "Added " + created + ", already in To-Do " + existing + ", failed " + failed + ".", outcomes));
    }

    @Override
    public void presentFailure(ImportTasksOutputBoundary.Failure failure) {
        final String message;
        switch (failure) {
            case INVALID_INPUT:
                message = "Select one or more dated suggestions first.";
                break;
            case SERVICE_BUSY:
                message = "Could not start the To-Do import. Try again.";
                break;
            default:
                message = "The To-Do import failed unexpectedly. Try again.";
                break;
        }
        model.setState(new ImportTasksViewModel.State(message, List.of()));
    }

    private static int count(ImportTasksOutputData output, ImportTasksOutputData.Status status) {
        return (int) output.outcomes.stream().filter(outcome -> outcome.status == status).count();
    }

    private static ImportTasksViewModel.Status status(ImportTasksOutputData.Status status) {
        switch (status) {
            case CREATED:
                return ImportTasksViewModel.Status.CREATED;
            case ALREADY_EXISTS:
                return ImportTasksViewModel.Status.ALREADY_EXISTS;
            default:
                return ImportTasksViewModel.Status.FAILED;
        }
    }
}
