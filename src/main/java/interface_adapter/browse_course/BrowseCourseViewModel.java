package interface_adapter.browse_course;

import java.net.URI;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

public final class BrowseCourseViewModel {
    public static final class State {
        public final long courseId;
        public final String courseName;
        public final String title;
        public final String html;
        public final URI source;
        public final String status;
        public final boolean loading;

        State(long courseId, String courseName, String title, String html,
              URI source, String status, boolean loading) {
            this.courseId = courseId;
            this.courseName = courseName;
            this.title = title;
            this.html = html;
            this.source = source;
            this.status = status;
            this.loading = loading;
        }
    }

    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private State state = new State(0, "", "", "", null, "", false);

    public State state() { return state; }

    public void addListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }

    void publish(State next) {
        State previous = state;
        state = next;
        changes.firePropertyChange("state", previous, next);
    }
}
