package interface_adapter.saved_resources;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;

public final class SavedResourcesViewModel {

    public static final class State {
        public final List<SavedResourceViewData> resources;
        public final boolean successful;
        public final String message;

        public State(
                List<SavedResourceViewData> resources,
                boolean successful,
                String message) {

            this.resources = resources == null
                    ? List.of()
                    : List.copyOf(resources);

            this.successful = successful;
            this.message = message;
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
