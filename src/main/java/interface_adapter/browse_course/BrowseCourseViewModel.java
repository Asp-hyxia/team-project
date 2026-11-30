package interface_adapter.browse_course;

import java.net.URI;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;

public final class BrowseCourseViewModel {
    public enum Section { MODULES, PAGES, FILES }

    public static final class Tab {
        public final String title;
        public final Section section;
        public final URI source;

        Tab(String title, Section section, URI source) {
            this.title = title;
            this.section = section;
            this.source = source;
        }
    }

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
        public final String html;
        public final URI pageSource;
        public final URI source;
        public final String status;
        public final boolean loading;

        State(long courseId, String courseName, URI source, String html, URI pageSource, String status, boolean loading) {
            this.courseId = courseId;
            this.courseName = courseName;
            this.html = html;
            this.pageSource = pageSource;
            this.source = source;
            this.status = status;
            this.loading = loading;
        }
    }

    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private State state = new State(0, "", null, "", null, "", false);
    private boolean modulesHome;
    private List<Tab> tabs = List.of();
    private String navigationWarning = "";
    private long courseRevision;

    public State state() { return state; }
    public boolean modulesHome() { return modulesHome; }
    public List<Tab> tabs() { return tabs; }
    public String navigationWarning() { return navigationWarning; }
    public long courseRevision() { return courseRevision; }

    void courseOpened(boolean modulesHome, List<Tab> tabs, String navigationWarning) {
        this.modulesHome = modulesHome;
        this.tabs = List.copyOf(tabs);
        this.navigationWarning = navigationWarning;
        courseRevision++;
    }


    public void addListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }

    void catalogChanged() {
        changes.firePropertyChange("catalog", null, state.courseId);
    }

    void publish(State next) {
        State previous = state;
        state = next;
        changes.firePropertyChange("state", previous, next);
    }
}
