package interface_adapter.browse_course;

import java.net.URI;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;

public final class BrowseCourseViewModel {
    public enum Section { MODULES, PAGES, FILES }

    public static final class Row {
        public final String title;
        public final long moduleId;
        public final int indent;
        public final URI source;

        Row(String title, long moduleId, int indent, URI source) {
            this.title = title;
            this.moduleId = moduleId;
            this.indent = indent;
            this.source = source;
        }
    }

    public static final class Directory {
        public final List<Row> rows;
        public final List<String> warnings;
        public final String error;

        Directory(List<Row> rows, List<String> warnings, String error) {
            this.rows = rows;
            this.warnings = warnings;
            this.error = error;
        }
    }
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
    private boolean modulesHome;
    private long courseRevision;
    private URI failedPage;

    public State state() { return state; }
    public boolean modulesHome() { return modulesHome; }
    public long courseRevision() { return courseRevision; }
    public URI failedPage() { return failedPage; }

    void courseOpened(boolean modulesHome) {
        this.modulesHome = modulesHome;
        courseRevision++;
    }

    void setFailedPage(URI failedPage) { this.failedPage = failedPage; }

    public void addListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }

    void publish(State next) {
        State previous = state;
        state = next;
        changes.firePropertyChange("state", previous, next);
    }
}
