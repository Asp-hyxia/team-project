package interface_adapter.saved_resources;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SavedResourcesViewModel {

    public static final class State {
        public final List<SavedResourceViewData> resources;
        /** Resources grouped by course name, in the order supplied by the use case. */
        public final Map<String, List<SavedResourceViewData>> groups;
        public final boolean successful;
        public final String message;

        public State(List<SavedResourceViewData> resources, boolean successful, String message) {
            this.resources = resources == null ? List.of() : List.copyOf(resources);
            this.groups = groupByCourse(this.resources);
            this.successful = successful;
            this.message = message;
        }

        private static Map<String, List<SavedResourceViewData>> groupByCourse(List<SavedResourceViewData> items) {
            Map<String, List<SavedResourceViewData>> building = new LinkedHashMap<>();
            for (SavedResourceViewData item : items) {
                building.computeIfAbsent(item.getCourseName(), key -> new ArrayList<>()).add(item);
            }
            Map<String, List<SavedResourceViewData>> result = new LinkedHashMap<>();
            building.forEach((course, list) -> result.put(course, List.copyOf(list)));
            return Collections.unmodifiableMap(result);
        }
    }

    private volatile State state = new State(
            List.of(),
            true,
            "Loading saved resources..."
    );

    private final PropertyChangeSupport changes =
            new PropertyChangeSupport(this);

    public State getState() {
        return state;
    }

    public void setState(State next) {
        State previous = state;
        state = next;
        changes.firePropertyChange("state", previous, next);
    }

    public void addListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }
}
