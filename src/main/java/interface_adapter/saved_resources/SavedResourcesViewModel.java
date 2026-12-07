package interface_adapter.saved_resources;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * View model for the UC4 Saved view.
 */
public final class SavedResourcesViewModel {
    private final AtomicReference<State> state =
        new AtomicReference<>(new State(List.of(), true, "Loading saved resources..."));
    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);

    public State getState() {
        return state.get();
    }

    /**
     * Replaces the current state and notifies listeners.
     *
     * @param next the new state
     */
    public void setState(State next) {
        final State previous = state.getAndSet(next);
        changes.firePropertyChange("state", previous, next);
    }

    /**
     * Registers a listener that is notified whenever the state changes.
     *
     * @param listener the listener to add
     */
    public void addListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }

    /**
     * Immutable snapshot of what the Saved view shows.
     */
    public static final class State {
        private final List<SavedResourceViewData> resources;
        private final Map<String, List<SavedResourceViewData>> groups;
        private final boolean successful;
        private final String message;

        public State(List<SavedResourceViewData> resources, boolean successful, String message) {
            this.resources = List.copyOf(Objects.requireNonNullElse(resources, List.of()));
            this.groups = groupByCourse(this.resources);
            this.successful = successful;
            this.message = message;
        }

        public List<SavedResourceViewData> getResources() {
            return resources;
        }

        /**
         * Returns resources grouped by course name, in the order supplied by the use case.
         *
         * @return an unmodifiable map from course name to its resources
         */
        public Map<String, List<SavedResourceViewData>> getGroups() {
            return groups;
        }

        public boolean isSuccessful() {
            return successful;
        }

        public String getMessage() {
            return message;
        }

        private static Map<String, List<SavedResourceViewData>> groupByCourse(List<SavedResourceViewData> items) {
            final Map<String, List<SavedResourceViewData>> building = new LinkedHashMap<>();
            for (SavedResourceViewData item : items) {
                building.computeIfAbsent(item.getCourseName(), key -> new ArrayList<>()).add(item);
            }
            final Map<String, List<SavedResourceViewData>> result = new LinkedHashMap<>();
            building.forEach((course, list) -> result.put(course, List.copyOf(list)));
            return Collections.unmodifiableMap(result);
        }
    }
}
