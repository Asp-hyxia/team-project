package end_to_end;

import app.AppBuilder;
import data_access.DemoResourceGateway;
import data_access.UnconfiguredAgentGateway;
import data_access.canvas.CanvasCourseContentGateway;
import data_access.canvas.CanvasResourceGateway;
import java.awt.Component;
import java.awt.Container;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JEditorPane;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;
import org.junit.jupiter.api.Test;
import support.BrowseCanvasFixture;
import use_case.browse_course.BrowseCourseInteractor;
import static org.junit.jupiter.api.Assertions.*;

class BrowseCourseEndToEndTest {
    @Test void browsingAndChrisQuestionPanelShareTheOpenCourse() throws Exception {
        try (var canvas = new BrowseCanvasFixture()) {
            var worker = Executors.newSingleThreadExecutor();
            try {
                var origin = canvas.origin();
                var gateway = new CanvasResourceGateway(origin, "uc3-fixture");
                var content = new CanvasCourseContentGateway(gateway);
                var browse = new BrowseCourseInteractor(gateway, origin);
                JSplitPane workspace = edt(() -> {
                    var tabs = AppBuilder.build(new DemoResourceGateway(), gateway, new UnconfiguredAgentGateway(),
                            worker, browse, content, prompt -> {
                                if (prompt.getUserParts().get(0).contains("What are the notes?")) {
                                    assertTrue(prompt.getUserParts().get(1).contains("Bring your notes."));
                                    return "Automatic reference answer.";
                                }
                                assertTrue(prompt.getUserParts().get(1).contains("Course home"));
                                return "Fixture answer.";
                            });
                    assertEquals(1, tabs.getTabCount());
                    assertEquals(-1, tabs.indexOfTab("Resources"));
                    return (JSplitPane) tabs.getComponentAt(tabs.indexOfTab("Browse course"));
                });
                var browser = edt(workspace::getLeftComponent);
                edt(() -> {
                    find(browser, JTextField.class).setText(origin.resolve("/courses/42").toString());
                    find(browser, JButton.class).doClick(0);
                    return null;
                });
                drain(worker);
                drain(worker);
                drain(worker);
                var questions = edt(workspace::getRightComponent);
                edt(() -> {
                    var reference = find(questions, JCheckBox.class);
                    assertEquals("Welcome", reference.getText());
                    reference.setSelected(true);
                    find(questions, JTextArea.class).setText("What is on the course home?");
                    find(questions, JButton.class, button -> "Send".equals(button.getText())).doClick(0);
                    return null;
                });
                drain(worker);
                drain(worker);
                String conversation = edt(() -> find(questions, JEditorPane.class).getText());
                assertTrue(conversation.contains("Fixture answer."), conversation);
                assertTrue(conversation.contains("/courses/42/pages/welcome"));
                edt(() -> {
                    find(questions, JCheckBox.class).setSelected(false);
                    find(questions, JTextArea.class).setText("What are the notes?");
                    find(questions, JButton.class, button -> "Send".equals(button.getText())).doClick(0);
                    return null;
                });
                drain(worker);
                drain(worker);
                String automatic = edt(() -> find(questions, JEditorPane.class).getText());
                assertTrue(automatic.contains("Automatic reference answer."), automatic);
                assertTrue(automatic.contains("/courses/42/pages/notes"));
                edt(() -> {
                    find(browser, JButton.class, button -> "Open course".equals(button.getText())).doClick(0);
                    return null;
                });
                drain(worker);
                assertSame(questions, edt(workspace::getRightComponent));
            } finally {
                worker.shutdownNow();
            }
        }
    }

    @Test void opensCourseAndExpandsModuleThroughSwing() throws Exception {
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
                var tree = edt(() -> find(panel, JTree.class));
                var open = edt(() -> find(panel, JButton.class));
                assertEquals("Open course", edt(open::getText));

                edt(() -> {
                    address.setText(origin.resolve("/courses/42").toString());
                    open.doClick(0);
                    return null;
                });
                drain(worker);
                edt(() -> {
                    assertTrue(find(panel, JEditorPane.class).getText().contains("Course home"));
                    assertEquals(2, tree.getRowCount());
                    assertEquals("Home", tree.getPathForRow(0).getLastPathComponent().toString());
                    assertEquals("Syllabus", tree.getPathForRow(1).getLastPathComponent().toString());
                    return null;
                });
                edt(() -> {
                    var preview = find(panel, JEditorPane.class);
                    var event = new HyperlinkEvent(preview, HyperlinkEvent.EventType.ACTIVATED,
                            null, "/courses/42/pages/notes");
                    for (var listener : preview.getHyperlinkListeners()) { listener.hyperlinkUpdate(event); }
                    return null;
                });
                drain(worker);
                assertTrue(edt(() -> find(panel, JEditorPane.class).getText()).contains("Bring your notes."));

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
        return find(component, type, ignored -> true);
    }

    private static <T extends Component> T find(Component component, Class<T> type, Predicate<T> matches) {
        if (type.isInstance(component) && matches.test(type.cast(component))) { return type.cast(component); }
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                T found = find(child, type, matches);
                if (found != null) { return found; }
            }
        }
        return null;
    }
}
