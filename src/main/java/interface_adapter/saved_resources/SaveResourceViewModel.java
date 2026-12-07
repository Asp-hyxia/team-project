package interface_adapter.saved_resources;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.concurrent.atomic.AtomicReference;

public final class SaveResourceViewModel {
    private final AtomicReference<State> state =
        new AtomicReference<>(new State("Select a resource and save it.", false, false));

    private final PropertyChangeSupport changes =
        new PropertyChangeSupport(this);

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
     * Registers a listener that is told when the state changes.
     *
     * @param listener the listener to add
     */
    public void addListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }

    public static final class State {
        private final String message;
        private final boolean successful;
        private final boolean alreadySaved;

        public State(String message, boolean successful, boolean alreadySaved) {
            this.message = message;
            this.successful = successful;
            this.alreadySaved = alreadySaved;
        }

        public String getMessage() {
            return message;
        }

        public boolean isSuccessful() {
            return successful;
        }

        public boolean isAlreadySaved() {
            return alreadySaved;
        }
    }
}
