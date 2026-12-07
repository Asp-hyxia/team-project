package interface_adapter.saved_resources;

import java.util.List;

/** UC4's outgoing port: hands saved items checked in the Saved view to another feature. */
@FunctionalInterface
public interface SavedReferenceHandoff {

    /** Called on the Swing event dispatch thread with the checked items in selection order. */
    Outcome use(List<SavedResourceViewData> selected);

    /** Whether any item was accepted, and the feedback to show the student. */
    final class Outcome {
        public final boolean used;
        public final String message;

        public Outcome(boolean used, String message) {
            this.used = used;
            this.message = message == null ? "" : message;
        }
    }
}
