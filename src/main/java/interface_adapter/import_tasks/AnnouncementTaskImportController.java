package interface_adapter.import_tasks;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.stream.Collectors;

import use_case.import_tasks.ImportTasksInputBoundary;
import use_case.import_tasks.ImportTasksInputData;

/** Schedules UC5's import use case off the Event Dispatch Thread. */
public final class AnnouncementTaskImportController {
    private final ImportTasksInputBoundary interactor;
    private final Executor worker;
    private final Runnable onRejected;

    public AnnouncementTaskImportController(ImportTasksInputBoundary interactor, Executor worker,
            Runnable onRejected) {
        this.interactor = Objects.requireNonNull(interactor);
        this.worker = Objects.requireNonNull(worker);
        this.onRejected = Objects.requireNonNull(onRejected);
    }

    public void importSelected(List<Candidate> candidates) {
        final ImportTasksInputData input = new ImportTasksInputData(candidates.stream().map(Candidate::toInput).collect(Collectors.toList()));
        try {
            worker.execute(() -> interactor.execute(input));
        }
        catch (RejectedExecutionException exception) {
            onRejected.run();
        }
    }

    /** Selected suggestion supplied by the announcement view. */
    public static final class Candidate {
        private final String sourceUrl;
        private final String title;
        private final String due;
        private final LocalDate dueDate;
        private final Instant dueAt;

        public Candidate(String sourceUrl, String title, String due, LocalDate dueDate, Instant dueAt) {
            this.sourceUrl = sourceUrl;
            this.title = title;
            this.due = due;
            this.dueDate = dueDate;
            this.dueAt = dueAt;
        }

        private ImportTasksInputData.Candidate toInput() {
            return new ImportTasksInputData.Candidate(sourceUrl, title, due, dueDate, dueAt);
        }
    }
}
