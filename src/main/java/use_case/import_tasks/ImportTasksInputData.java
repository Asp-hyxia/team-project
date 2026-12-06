package use_case.import_tasks;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** The selected suggestions the student asked to import into UC1. */
public final class ImportTasksInputData {
    public final List<Candidate> candidates;

    public ImportTasksInputData(List<Candidate> candidates) {
        this.candidates = List.copyOf(Objects.requireNonNull(candidates));
    }

    /** One selected suggestion; dueDate and dueAt carry at most one non-null value. */
    public static final class Candidate {
        public final String announcementUrl;
        public final String title;
        /** Display text, also used to keep the stable import key unchanged. */
        public final String due;
        public final LocalDate dueDate;
        public final Instant dueAt;

        public Candidate(String announcementUrl, String title, String due, LocalDate dueDate, Instant dueAt) {
            this.announcementUrl = Objects.requireNonNull(announcementUrl);
            this.title = Objects.requireNonNull(title);
            this.due = Objects.requireNonNull(due);
            this.dueDate = dueDate;
            this.dueAt = dueAt;
        }
    }
}
