package interface_adapter.manage_task;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;
import java.util.Objects;

/** Presentation-only state for UC1; contains no Task entities. */
public final class ManageTaskViewModel {

    public static final class Row {
        public final String id;
        public final String courseCode;
        public final String title;
        public final boolean completed;
        public final String due;
        public final String sourceUrl;

        public Row(String id, String courseCode, String title, boolean completed,
                   String due, String sourceUrl) {
            this.id = Objects.requireNonNull(id);
            this.courseCode = courseCode;
            this.title = Objects.requireNonNull(title);
            this.completed = completed;
            this.due = Objects.requireNonNull(due);
            this.sourceUrl = sourceUrl;
        }
    }

    public static final class State {
        public final List<Row> tasks;
        public final String message;

        public State(List<Row> tasks, String message) {
            this.tasks = List.copyOf(tasks);
            this.message = Objects.requireNonNull(message);
        }
    }

    private volatile State state = new State(List.of(), "Loading tasks...");
    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);

    public State getState() {
        return state;
    }

    public void setState(State next) {
        final State previous = state;
        state = Objects.requireNonNull(next);
        changes.firePropertyChange("state", previous, next);
    }

    public void addListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }
}
