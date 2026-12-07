package use_case.import_tasks;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** One outcome per requested candidate, in request order. */
public final class ImportTasksOutputData {
    public final List<Outcome> outcomes;

    public ImportTasksOutputData(List<Outcome> outcomes) {
        this.outcomes = List.copyOf(Objects.requireNonNull(outcomes));
    }

    public enum Status {
        CREATED, ALREADY_EXISTS, FAILED
    }

    public static final class Outcome {
        public final String announcementUrl;
        public final String title;
        public final String due;
        public final LocalDate dueDate;
        public final Instant dueAt;
        public final Status status;

        public Outcome(String announcementUrl, String title, String due, LocalDate dueDate, Instant dueAt,
                Status status) {
            this.announcementUrl = Objects.requireNonNull(announcementUrl);
            this.title = Objects.requireNonNull(title);
            this.due = Objects.requireNonNull(due);
            this.dueDate = dueDate;
            this.dueAt = dueAt;
            this.status = Objects.requireNonNull(status);
        }
    }
}
