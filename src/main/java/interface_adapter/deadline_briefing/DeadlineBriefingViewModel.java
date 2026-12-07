package interface_adapter.deadline_briefing;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;

public final class DeadlineBriefingViewModel {

    private final PropertyChangeSupport changes =
            new PropertyChangeSupport(this);

    private volatile DeadlineBriefingState state =
            new DeadlineBriefingState(
                    List.of(), null, null, ""
            );

    public DeadlineBriefingState getState() {
        return state;
    }

    public void setState(DeadlineBriefingState next) {
        final DeadlineBriefingState previous = state;
        state = next;
        changes.firePropertyChange("state", previous, next);
    }

    public void addListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }
}