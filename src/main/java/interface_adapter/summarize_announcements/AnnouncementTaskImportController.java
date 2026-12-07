package interface_adapter.summarize_announcements;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import use_case.import_tasks.ImportTasksInputBoundary;
import use_case.import_tasks.ImportTasksInputData;
import use_case.import_tasks.ImportTasksOutputBoundary;

/** Schedules UC5's import use case off the Event Dispatch Thread. */
public final class AnnouncementTaskImportController {
    private final ImportTasksInputBoundary interactor;
    private final Executor worker;
    private final ImportTasksErrorCallback onError;

    public AnnouncementTaskImportController(ImportTasksInputBoundary interactor, Executor worker,
            ImportTasksErrorCallback onError) {
        this.interactor = Objects.requireNonNull(interactor);
        this.worker = Objects.requireNonNull(worker);
        this.onError = Objects.requireNonNull(onError);
    }

    public void importSelected(List<SummarizeAnnouncementsViewModel.DeadlineCandidate> selected) {
        final List<ImportTasksInputData.Candidate> candidates = new ArrayList<>();
        for (SummarizeAnnouncementsViewModel.DeadlineCandidate candidate : selected) {
            candidates.add(new ImportTasksInputData.Candidate(
                    candidate.sourceUrl, candidate.title, candidate.due, candidate.dueDate, candidate.dueAt));
        }
        final ImportTasksInputData input = new ImportTasksInputData(candidates);
        try {
            worker.execute(() -> interactor.execute(input));
        }
        catch (RejectedExecutionException exception) {
            onError.present(ImportTasksOutputBoundary.Failure.SERVICE_BUSY);
        }
    }
}
