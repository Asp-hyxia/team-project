package interface_adapter.announcements;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;
import java.util.Objects;

/** Immutable presentation state for the announcement list; no domain entities. */
public final class AnnouncementsViewModel {
    /** One announcement row with display-ready fields only. */
    public static final class Row {
        public final String url;
        public final String title;
        public final String posted;
        public final String plainText;

        public Row(String url, String title, String posted, String plainText) {
            this.url = Objects.requireNonNull(url);
            this.title = Objects.requireNonNull(title);
            this.posted = Objects.requireNonNull(posted);
            this.plainText = Objects.requireNonNull(plainText);
        }
    }

    public static final class State {
        public final List<Row> rows;
        public final String message;

        public State(List<Row> rows, String message) {
            this.rows = List.copyOf(rows);
            this.message = Objects.requireNonNull(message);
        }
    }

    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private volatile State state = new State(List.of(), "Select a course to view announcements.");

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
