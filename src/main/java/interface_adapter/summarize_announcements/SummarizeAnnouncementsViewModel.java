package interface_adapter.summarize_announcements;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** Immutable presentation snapshots; listeners dispatch onto their own UI thread. */
public final class SummarizeAnnouncementsViewModel {
    /** One dated announcement with its authoritative Canvas source link. */
    public static final class Row {
        public final String title;
        public final String date;
        public final String url;

        public Row(String title, String date, String url) {
            this.title = Objects.requireNonNull(title);
            this.date = Objects.requireNonNull(date);
            this.url = Objects.requireNonNull(url);
        }
    }

    /** A source-backed task or deadline suggestion from the selected announcement. */
    public static final class DeadlineCandidate {
        public final String title;
        public final String due;
        public final String evidence;
        public final LocalDate dueDate;
        public final Instant dueAt;
        public final String sourceUrl;

        public DeadlineCandidate(String title, String due, String evidence, LocalDate dueDate, Instant dueAt,
                String sourceUrl) {
            this.title = Objects.requireNonNull(title);
            this.due = Objects.requireNonNull(due);
            this.evidence = Objects.requireNonNull(evidence);
            this.dueDate = dueDate;
            this.dueAt = dueAt;
            this.sourceUrl = Objects.requireNonNull(sourceUrl);
        }
    }

    public static final class State {
        public final List<Row> rows;
        public final String summary;
        public final String message;
        public final String retrievalNote;
        public final List<DeadlineCandidate> deadlineCandidates;

        public State(List<Row> rows, String summary, String message, String retrievalNote,
                List<DeadlineCandidate> deadlineCandidates) {
            this.rows = List.copyOf(rows);
            this.summary = Objects.requireNonNull(summary);
            this.message = Objects.requireNonNull(message);
            this.retrievalNote = Objects.requireNonNull(retrievalNote);
            this.deadlineCandidates = List.copyOf(deadlineCandidates);
        }
    }

    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private volatile State state =
            new State(List.of(), "", "Select an announcement, then summarize it.", "", List.of());

    public State getState() {
        return state;
    }

    public void setState(State next) {
        final State previous = state;
        state = next;
        changes.firePropertyChange("state", previous, next);
    }

    public void addListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }
}
