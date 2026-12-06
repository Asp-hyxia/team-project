package interface_adapter.browse_course;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.net.URI;
import java.util.List;

import interface_adapter.browse_course.BrowseCourseDirectory.Tab;

/** Stores the current course, preview and directory state for the browsing UI. */
public final class BrowseCourseViewModel {
    /** Holds the currently displayed course and Page preview. */
    public static final class State {
        public final long courseId;
        public final String courseName;
        public final String html;
        public final URI pageSource;
        public final URI source;
        public final String status;
        public final boolean loading;

        State(
                long courseId,
                String courseName,
                URI source,
                String html,
                URI pageSource,
                String status,
                boolean loading) {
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

    /**
     * Returns the current browsing state.
     *
     * @return the current workspace state
     */
    public State state() {
        return state;
    }

    /**
     * Returns whether the course uses Modules as its home.
     *
     * @return whether Modules is the course homepage
     */
    public boolean modulesHome() {
        return modulesHome;
    }

    /**
     * Returns the current course navigation tabs.
     *
     * @return navigation tabs
     */
    public List<Tab> tabs() {
        return tabs;
    }

    /**
     * Returns the warning from loading course navigation.
     *
     * @return the navigation warning, or an empty string
     */
    public String navigationWarning() {
        return navigationWarning;
    }

    /**
     * Returns the revision that changes on each successful course open.
     *
     * @return the current course revision
     */
    public long courseRevision() {
        return courseRevision;
    }

    void courseOpened(boolean modulesHome, List<Tab> tabs, String navigationWarning) {
        this.modulesHome = modulesHome;
        this.tabs = List.copyOf(tabs);
        this.navigationWarning = navigationWarning;
        courseRevision++;
    }

    /**
     * Registers an observer for browsing state changes.
     *
     * @param listener observer for workspace state changes
     */
    public void addListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }

    void catalogChanged() {
        changes.firePropertyChange("catalog", null, state.courseId);
    }

    void publish(State next) {
        final State previous = state;
        state = next;
        changes.firePropertyChange("state", previous, next);
    }
}
