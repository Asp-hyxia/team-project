package interface_adapter.summarize_announcements;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** Import outcomes shown next to the selected suggestions. */
public final class ImportTasksViewModel {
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

    public static final class State {
        public final String message;
        public final List<Outcome> outcomes;

        public State(String message, List<Outcome> outcomes) {
            this.message = Objects.requireNonNull(message);
            this.outcomes = List.copyOf(outcomes);
        }
    }

    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private volatile State state = new State("", List.of());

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
