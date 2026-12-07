package end_to_end;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JEditorPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;

import org.junit.jupiter.api.Test;

import app.AppBuilder;
import data_access.DemoResourceGateway;
import data_access.UnconfiguredAgentGateway;
import data_access.canvas.CanvasCourseContentGateway;
import data_access.canvas.CanvasResourceGateway;
import data_access.mcp.HttpMcpToolGateway;
import data_access.mcp.McpCourseContentGateway;
import infrastructure.mcp.CanvasMcpServer;
import support.BrowseCanvasFixture;
import use_case.browse_course.BrowseCourseInteractor;

class BrowseCourseEndToEndTest {
    @Test void browsingAndChrisQuestionPanelShareTheOpenCourse() throws Exception {
        try (var canvas = new BrowseCanvasFixture()) {
            final var worker = Executors.newSingleThreadExecutor();
            final var origin = canvas.origin();
            final var gateway = new CanvasResourceGateway(origin, "uc3-fixture");
            try (var server = new CanvasMcpServer(gateway, gateway, new CanvasCourseContentGateway(gateway), "mcp-fixture")) {
                final var tools = new HttpMcpToolGateway(server.getEndpoint(), "mcp-fixture",
                        Set.of("list_courses", "list_resources", "read_page", "list_content", "read_content"));
                final var browse = new BrowseCourseInteractor(gateway, origin);
                final JSplitPane workspace = edt(() -> {
                    final var workspaceView = AppBuilder.buildBrowseWorkspace(browse, worker,
                            new McpCourseContentGateway(tools), prompt -> {
                                final String references = String.join("\n", prompt.getUserParts());
                                if (references.contains("Bring your notes.") && !references.contains("Read the syllabus.")) {
                                    final var titles = prompt.getSystemInstruction().lines().collect(java.util.stream.Collectors.toList());
                                    final String pdf = titles.stream().filter(line -> line.matches("[0-9]+\\. Readings.*"))
                                            .findFirst().orElseThrow();
                                    return "[[READ_SOURCE:" + pdf.substring(0, pdf.indexOf('.')) + "]]";
                                }
                                if (references.contains("Read the syllabus.")) {
                                    return references.contains("Bring your notes.") ? "Combined answer." : "PDF answer.";
                                }
                                assertTrue(references.contains("Course home"));
                                return "Fixture answer.";
                            }, null);
                    assertFalse(workspaceView instanceof javax.swing.JTabbedPane);
                    return (JSplitPane) workspaceView;
                });
                final var browser = edt(workspace::getLeftComponent);
                edt(() -> {
                    find(browser, JTextField.class).setText(origin.resolve("/courses/42").toString());
                    find(browser, JButton.class).doClick(0);
                    return null;
                });
                drain(worker);
                drain(worker);
                drain(worker);
                final var questions = edt(workspace::getRightComponent);
                edt(() -> {
                    final var reference = find(questions, JCheckBox.class);
                    assertEquals("Welcome", reference.getText());
                    reference.setSelected(true);
                    find(questions, JTextArea.class).setText("What is on the course home?");
                    find(questions, JButton.class, button -> "Send".equals(button.getText())).doClick(0);
                    return null;
                });
                drain(worker);
                drain(worker);
                final String conversation = edt(() -> find(questions, JEditorPane.class).getText());
                assertTrue(conversation.contains("Fixture answer."), conversation);
                assertTrue(conversation.contains("/courses/42/pages/welcome"));
                edt(() -> {
                    final var tree = find(browser, JTree.class);
                    for (int row = 0; row < tree.getRowCount(); row++) {
                        if ("Modules".equals(tree.getPathForRow(row).getLastPathComponent().toString())) {
                            tree.expandRow(row);
                            break;
                        }
                    }
                    return null;
                });
                drain(worker);
                edt(() -> {
                    final var tree = find(browser, JTree.class);
                    for (int row = 0; row < tree.getRowCount(); row++) {
                        if ("Start Here".equals(tree.getPathForRow(row).getLastPathComponent().toString())) {
                            tree.setSelectionRow(row);
                            break;
                        }
                    }
                    final var scan = find(browser, JButton.class, button -> "Find module PDFs".equals(button.getText()));
                    assertTrue(scan.isEnabled());
                    scan.doClick(0);
                    return null;
                });
                drain(worker);
                drain(worker);
                drain(worker);
                assertFalse(canvas.requests().contains("/courses/42/files/7/download"));
                assertEquals(1, java.util.Collections.frequency(canvas.requests(), "/api/v1/courses/42/modules/12/items"));
                edt(() -> {
                    assertNotNull(find(questions, JCheckBox.class, box -> "Extra notes".equals(box.getText())));
                    final var handout = find(questions, JCheckBox.class, box -> "Week 8 handout".equals(box.getText()));
                    assertNotNull(handout);
                    final var pageGroup = (javax.swing.JPanel) handout.getParent();
                    final var moduleGroup = (javax.swing.JPanel) pageGroup.getParent();
                    assertEquals("Notes", ((javax.swing.border.TitledBorder) pageGroup.getBorder()).getTitle());
                    assertEquals("Start Here", ((javax.swing.border.TitledBorder) moduleGroup.getBorder()).getTitle());
                    final var modulesGroup = (javax.swing.JPanel) moduleGroup.getParent();
                    final var moduleTitles = java.util.Arrays.stream(modulesGroup.getComponents())
                            .map(javax.swing.JPanel.class::cast)
                            .map(group -> ((javax.swing.border.TitledBorder) group.getBorder()).getTitle())
                            .collect(java.util.stream.Collectors.toList());
                    assertEquals(java.util.List.of("Start Here", "Week 2", "Week 10"), moduleTitles);
                    final var modulePdf = find(questions, JCheckBox.class, box -> "Readings PDF".equals(box.getText())
                            && "Start Here".equals(((javax.swing.border.TitledBorder)
                                    ((javax.swing.JPanel) box.getParent()).getBorder()).getTitle()));
                    final var directoryPdf = find(questions, JCheckBox.class, box -> "Readings PDF".equals(box.getText())
                            && "FILES".equals(((javax.swing.border.TitledBorder)
                                    ((javax.swing.JPanel) box.getParent()).getBorder()).getTitle()));
                    assertNotNull(modulePdf);
                    assertNotNull(directoryPdf);
                    modulePdf.setSelected(true);
                    assertTrue(directoryPdf.isSelected());
                    directoryPdf.setSelected(false);
                    assertFalse(modulePdf.isSelected());
                    assertTrue(find(questions, JCheckBox.class, box -> "Welcome".equals(box.getText())).isSelected());
                    return null;
                });
                assertTrue(edt(() -> find(questions, JEditorPane.class).getText()).contains("Fixture answer."));
                edt(() -> {
                    find(questions, JCheckBox.class).setSelected(false);
                    find(questions, JTextArea.class).setText("What are the notes?");
                    find(questions, JButton.class, button -> "Send".equals(button.getText())).doClick(0);
                    return null;
                });
                drain(worker);
                drain(worker);
                final String withNoReference = edt(() -> find(questions, JEditorPane.class).getText());
                assertTrue(withNoReference.contains("Combined answer."), withNoReference);
                assertTrue(withNoReference.contains("/courses/42/pages/notes"), withNoReference);
                assertTrue(withNoReference.contains("/courses/42/files/7"), withNoReference);
                assertFalse(withNoReference.contains("READ_SOURCE"), withNoReference);
                edt(() -> {
                    find(questions, JCheckBox.class, box -> "Week 8 handout".equals(box.getText())).setSelected(true);
                    find(questions, JTextArea.class).setText("What does the syllabus PDF say?");
                    find(questions, JButton.class, button -> "Send".equals(button.getText())).doClick(0);
                    return null;
                });
                drain(worker);
                drain(worker);
                assertTrue(edt(() -> find(questions, JEditorPane.class).getText()).contains("PDF answer."));
                assertTrue(edt(() -> find(questions, JEditorPane.class).getText()).contains("/courses/42/files/8"));
                edt(() -> {
                    find(browser, JButton.class, button -> "Open course".equals(button.getText())).doClick(0);
                    return null;
                });
                drain(worker);
                assertSame(questions, edt(workspace::getRightComponent));
            }
            finally {
                worker.shutdownNow();
            }
        }
    }

    @Test void opensCourseAndExpandsModuleThroughSwing() throws Exception {
        try (var canvas = new BrowseCanvasFixture()) {
            final var worker = Executors.newSingleThreadExecutor();
            try {
                final var origin = canvas.origin();
                final var gateway = new CanvasResourceGateway(origin, "uc3-fixture");
                final var browse = new BrowseCourseInteractor(gateway, origin);
                final Component panel = edt(() -> {
                    final var tabs = AppBuilder.build(new DemoResourceGateway(), gateway,
                            new UnconfiguredAgentGateway(), worker, browse);
                    final int tab = tabs.indexOfTab("Browse course");
                    assertTrue(tab >= 0);
                    tabs.setSelectedIndex(tab);
                    return tabs.getSelectedComponent();
                });
                final var address = edt(() -> find(panel, JTextField.class));
                final var tree = edt(() -> find(panel, JTree.class));
                final var open = edt(() -> find(panel, JButton.class));
                assertEquals("Open course", edt(open::getText));

                edt(() -> {
                    address.setText(origin.resolve("/courses/42").toString());
                    open.doClick(0);
                    return null;
                });
                drain(worker);
                edt(() -> {
                    assertTrue(find(panel, JEditorPane.class).getText().contains("Course home"));
                    assertEquals(3, tree.getRowCount());
                    assertEquals("Home", tree.getPathForRow(0).getLastPathComponent().toString());
                    assertEquals("Modules", tree.getPathForRow(1).getLastPathComponent().toString());
                    assertEquals("Syllabus", tree.getPathForRow(2).getLastPathComponent().toString());
                    return null;
                });
                edt(() -> {
                    final var preview = find(panel, JEditorPane.class);
                    final var event = new HyperlinkEvent(preview, HyperlinkEvent.EventType.ACTIVATED,
                            null, "/courses/42/pages/notes");
                    for (var listener : preview.getHyperlinkListeners()) {
                        listener.hyperlinkUpdate(event);
                    }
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
            }
            finally {
                worker.shutdownNow();
            }
        }
    }

    private static void drain(java.util.concurrent.ExecutorService worker) throws Exception {
        worker.submit(() -> { }).get(5, TimeUnit.SECONDS);
        edt(() -> null);
    }

    private static <T> T edt(Callable<T> action) throws Exception {
        final FutureTask<T> result = new FutureTask<>(action);
        SwingUtilities.invokeLater(result);
        return result.get(5, TimeUnit.SECONDS);
    }

    private static <T extends Component> T find(Component component, Class<T> type) {
        return find(component, type, ignored -> true);
    }

    private static <T extends Component> T find(Component component, Class<T> type, Predicate<T> matches) {
        if (type.isInstance(component) && matches.test(type.cast(component))) {
            return type.cast(component);
        }
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                final T found = find(child, type, matches);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
