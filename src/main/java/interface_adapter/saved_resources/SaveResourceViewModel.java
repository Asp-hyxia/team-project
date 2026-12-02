package interface_adapter.saved_resources;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

public final class SaveResourceViewModel {
    public static final class State {
        public final String message;
        public final boolean successful;
        public final boolean alreadySaved;

        public State(String message, boolean successful, boolean alreadySaved) {
            this.message = message;
            this.successful = successful;
            this.alreadySaved = alreadySaved;
        }
    }

    private volatile State state =
            new State("Select a resource and save it.", false, false);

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
