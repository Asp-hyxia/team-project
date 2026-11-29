package end_to_end;

import app.AppBuilder;
import data_access.DemoResourceGateway;
import data_access.UnconfiguredAgentGateway;
import data_access.canvas.CanvasResourceGateway;
import java.awt.Component;
import java.awt.Container;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;
import org.junit.jupiter.api.Test;
import support.BrowseCanvasFixture;
import use_case.browse_course.BrowseCourseInteractor;
import static org.junit.jupiter.api.Assertions.*;

class BrowseCourseEndToEndTest {
    @Test void opensCourseFollowsPreviewLinkAndExpandsModuleThroughSwing() throws Exception {
        try (var canvas = new BrowseCanvasFixture()) {
            var worker = Executors.newSingleThreadExecutor();
            try {
                var origin = canvas.origin();
                var gateway = new CanvasResourceGateway(origin, "uc3-fixture");
                var browse = new BrowseCourseInteractor(gateway, origin);
                Component panel = edt(() -> {
                    var tabs = AppBuilder.build(new DemoResourceGateway(), gateway,
                            new UnconfiguredAgentGateway(), worker, browse);
                    int tab = tabs.indexOfTab("Browse course");
                    assertTrue(tab >= 0);
                    tabs.setSelectedIndex(tab);
                    return tabs.getSelectedComponent();
                });
                var address = edt(() -> find(panel, JTextField.class));
                var preview = edt(() -> find(panel, JEditorPane.class));
                var tree = edt(() -> find(panel, JTree.class));
                var open = edt(() -> find(panel, JButton.class));
                assertEquals("Open course", edt(open::getText));

                edt(() -> {
                    address.setText(origin.resolve("/courses/42").toString());
                    open.doClick(0);
                    return null;
                });
                drain(worker);
                edt(() -> { assertTrue(preview.getText().contains("Course home")); return null; });

                edt(() -> {
                    var link = new HyperlinkEvent(preview, HyperlinkEvent.EventType.ACTIVATED,
                            null, "/courses/42/pages/notes");
                    for (var listener : preview.getHyperlinkListeners()) { listener.hyperlinkUpdate(link); }
                    return null;
                });
                drain(worker);
                assertTrue(edt(preview::getText).contains("Bring your notes."));

                edt(() -> {
                    address.setText(origin.resolve("/courses/43").toString());
                    open.doClick(0);
                    return null;
                });
                drain(worker);
                drain(worker);
                edt(() -> {
                    assertEquals("Start Here", tree.getPathForRow(1).getLastPathComponent().toString());
                    assertFalse(canvas.requests().contains("/api/v1/courses/43/modules/12/items"));
                    tree.expandRow(1);
                    return null;
                });
                drain(worker);
                assertEquals("Readings PDF", edt(() -> tree.getPathForRow(2).getLastPathComponent().toString()));
            } finally {
                worker.shutdownNow();
            }
        }
    }

    private static void drain(java.util.concurrent.ExecutorService worker) throws Exception {
        worker.submit(() -> { }).get(5, TimeUnit.SECONDS);
        edt(() -> null);
    }

    private static <T> T edt(Callable<T> action) throws Exception {
        FutureTask<T> result = new FutureTask<>(action);
        SwingUtilities.invokeLater(result);
        return result.get(5, TimeUnit.SECONDS);
    }

    private static <T extends Component> T find(Component component, Class<T> type) {
        if (type.isInstance(component)) { return type.cast(component); }
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                T found = find(child, type);
                if (found != null) { return found; }
            }
        }
        return null;
    }
}
