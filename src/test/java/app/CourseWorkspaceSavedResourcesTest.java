package app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.text.StyleConstants;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import data_access.local.LocalCourseDefaults;
import data_access.local.LocalSavedResourceGateway;
import entity.Course;
import entity.SavedResource;
import interface_adapter.find_resources.ResourcesViewModel;
import use_case.ask_page.PageContent;
import use_case.browse_course.BrowseCourseInteractor;
import use_case.browse_course.CourseBrowseGateway;
import use_case.browse_course.CourseNavigation;
import use_case.mcp.McpToolGateway;

final class CourseWorkspaceSavedResourcesTest {
    private static final URI ORIGIN = URI.create("https://canvas.example.edu");
    private static final URI COURSE = ORIGIN.resolve("/courses/42");
    private static final URI CATALOG_PAGE = ORIGIN.resolve("/courses/42/pages/lecture");
    private static final URI CITED_PAGE = ORIGIN.resolve("/courses/42/pages/assignment");

    @TempDir
    Path temporary;

    @Test
    void opensAFavoriteFromTheDropdownAndLoadsItsQuestions() throws Exception {
        final var favorites = new ResourcesViewModel();
        final var browse = new BrowseCourseInteractor(canvas(), ORIGIN);
        final Runnable reload = () -> favorites.setState(new ResourcesViewModel.State(
                List.of(new ResourcesViewModel.CourseOption(42, "Design")), List.of(), ""));
        final var tabs = edt(() -> AppBuilder.buildMcpWorkspace(tools(), Runnable::run, browse, prompt -> "unused",
                null, course -> List.of(), new LocalSavedResourceGateway(temporary.resolve("favorites-saved.json")),
                favorites, reload));
        final var workspace = edt(() -> find(tabs.getComponentAt(0), JSplitPane.class));
        edt(() -> {
            final Component browser = workspace.getLeftComponent();
            assertNull(find(browser, JTextField.class));
            assertFalse(find(browser, JComboBox.class).isEnabled());
            button(browser, "Reload favorites").doClick(0);
            return null;
        });
        edt(() -> {
            final var picker = find(workspace.getLeftComponent(), JComboBox.class);
            assertTrue(picker.isEnabled());
            assertEquals("Design", picker.getItemAt(0).toString());
            assertEquals(-1, picker.getSelectedIndex());
            picker.setSelectedIndex(0);
            return null;
        });
        edt(() -> {
            assertNotNull(label(workspace.getLeftComponent(), "Design"));
            assertNotNull(find(workspace.getRightComponent(), view.CourseQuestionView.class));
            return null;
        });
    }

    @Test
    void savesFromTheCourseDirectoryAndQuestionCitationInTheLiveWorkspace() throws Exception {
        final Path store = temporary.resolve("saved-resources.json");
        final Path configuration = temporary.resolve(LocalCourseDefaults.FILE_NAME);
        Files.writeString(configuration, "{\"" + COURSE + "\":[\"assignment\"]}");
        final var defaults = new LocalCourseDefaults(configuration, ORIGIN);
        final var browse = new BrowseCourseInteractor(canvas(), ORIGIN);
        final var tabs = edt(() -> AppBuilder.buildMcpWorkspace(tools(), Runnable::run, browse,
                prompt -> {
                    assertTrue(String.join("\n", prompt.getUserParts()).contains("The assignment is due Friday."));
                    return "Submit the assignment on **Friday**.\n\n"
                            + "| Item | Due |\n| --- | --- |\n| Assignment | Friday |";
                }, null, defaults, new LocalSavedResourceGateway(store)));
        final var workspace = edt(() -> {
            assertEquals(2, tabs.getTabCount());
            assertEquals("Browse course", tabs.getTitleAt(tabs.getSelectedIndex()));
            assertEquals("Saved", tabs.getTitleAt(1));
            return find(tabs.getSelectedComponent(), JSplitPane.class);
        });
        edt(() -> {
            final Component browser = workspace.getLeftComponent();
            assertFalse(button(browser, "Save selected resource").isEnabled());
            find(browser, JTextField.class).setText(COURSE.toString());
            button(browser, "Open course").doClick(0);
            return null;
        });
        edt(() -> {
            final var directory = find(workspace.getLeftComponent(), JTree.class);
            directory.expandRow(0);
            return null;
        });
        edt(() -> {
            final Component browser = workspace.getLeftComponent();
            final var directory = find(browser, JTree.class);
            assertEquals("Lecture notes", directory.getPathForRow(1).getLastPathComponent().toString());
            directory.setSelectionRow(1);
            final var save = button(browser, "Save selected resource");
            assertTrue(save.isEnabled());
            save.doClick(0);
            final Component questions = workspace.getRightComponent();
            assertFalse(find(questions, JCheckBox.class).isSelected());
            assertNotNull(label(questions, "1 / 3 references (1 default)"));
            find(questions, JTextArea.class).setText("When is the assignment due?");
            button(questions, "Send").doClick(0);
            return null;
        });
        edt(() -> {
            final var conversation = find(workspace.getRightComponent(), JTextPane.class);
            final var document = conversation.getStyledDocument();
            final String transcript = document.getText(0, document.getLength());
            final int due = transcript.indexOf("Friday");
            assertTrue(due >= 0);
            assertTrue(StyleConstants.isBold(document.getCharacterElement(due).getAttributes()));
            final int table = transcript.indexOf("Item\tDue");
            assertTrue(table >= 0);
            assertTrue(StyleConstants.getComponent(document.getCharacterElement(table).getAttributes())
                    instanceof JEditorPane);
            final int source = transcript.indexOf(CITED_PAGE.toString());
            assertTrue(source > table);
            assertTrue(StyleConstants.isUnderline(document.getCharacterElement(source).getAttributes()));
            JButton save = null;
            for (int index = 0; index < document.getLength(); index++) {
                final Component component = StyleConstants.getComponent(document.getCharacterElement(index).getAttributes());
                if (component instanceof JButton) {
                    save = (JButton) component;
                    break;
                }
            }
            assertNotNull(save);
            assertEquals("Save Assignment", save.getAccessibleContext().getAccessibleName());
            save.doClick(0);
            tabs.setSelectedIndex(1);
            return null;
        });
        edt(() -> {
            assertNotNull(button(tabs.getSelectedComponent(), "Lecture notes"));
            assertNotNull(button(tabs.getSelectedComponent(), "Assignment"));
            return null;
        });

        final var saved = new LocalSavedResourceGateway(store).findAll();
        assertEquals(List.of(CATALOG_PAGE, CITED_PAGE), saved.stream()
                .map(SavedResource::getSourceUrl).collect(java.util.stream.Collectors.toList()));
        assertTrue(saved.stream().allMatch(resource ->
                Long.valueOf(42).equals(resource.getCourseId()) && "Design".equals(resource.getCourseName())));
    }

    @Test
    void usesACheckedSavedPageAsACourseQuestionReference() throws Exception {
        final Path store = temporary.resolve("saved-resources.json");
        // Confirm the method name in SavedResourceGateway; it may be save(...) or similar.
        new LocalSavedResourceGateway(store).save("Assignment", CITED_PAGE, 42L, "Design");
        final var browse = new BrowseCourseInteractor(canvas(), ORIGIN);
        final var tabs = edt(() -> AppBuilder.buildMcpWorkspace(tools(), Runnable::run, browse,
                prompt -> "unused", null, course -> List.of(), new LocalSavedResourceGateway(store)));

        // No course is open yet.
        edt(() -> {
            tabs.setSelectedIndex(1);
            final Component saved = tabs.getSelectedComponent();
            checkbox(saved, "Select Assignment").setSelected(true);
            button(saved, "Use as references").doClick(0);
            assertNotNull(label(saved, "Open a course in Browse course first."));
            assertEquals("Saved", tabs.getTitleAt(tabs.getSelectedIndex()));
            return null;
        });

        edt(() -> {
            final Component browser = find(tabs.getComponentAt(0), JSplitPane.class).getLeftComponent();
            find(browser, JTextField.class).setText(COURSE.toString());
            button(browser, "Open course").doClick(0);
            return null;
        });
        for (int i = 0; i < 3; i++) { edt(() -> null); }   // let the question panel load its catalog

        edt(() -> {
            final Component saved = tabs.getComponentAt(1);
            assertTrue(checkbox(saved, "Select Assignment").isSelected());
            button(saved, "Use as references").doClick(0);

            assertEquals("Saved", tabs.getTitleAt(tabs.getSelectedIndex()));
            final Component questions = find(tabs.getComponentAt(0), JSplitPane.class).getRightComponent();
            assertTrue(find(questions, JCheckBox.class, box -> "Assignment".equals(box.getText())).isSelected());
            assertNotNull(label(tabs.getComponentAt(0), "Saved references selected in Course questions."));
            assertNotNull(label(tabs.getComponentAt(1), "Saved references selected in Course questions."));
            return null;
        });
    }

    @Test
    void keepsCheckedItemsAndNamesTheOnesCourseQuestionsCannotUse() throws Exception {
        final Path store = temporary.resolve("saved-resources.json");
        final var gateway = new LocalSavedResourceGateway(store);
        gateway.save("Assignment", CITED_PAGE, 42L, "Design");
        gateway.save("Quiz 3", ORIGIN.resolve("/courses/42/quizzes/3"), 42L, "Design");
        final var browse = new BrowseCourseInteractor(canvas(), ORIGIN);
        final var tabs = edt(() -> AppBuilder.buildMcpWorkspace(tools(), Runnable::run, browse,
                prompt -> "unused", null, course -> List.of(), new LocalSavedResourceGateway(store)));

        edt(() -> {
            final Component browser = find(tabs.getComponentAt(0), JSplitPane.class).getLeftComponent();
            find(browser, JTextField.class).setText(COURSE.toString());
            button(browser, "Open course").doClick(0);
            return null;
        });
        for (int i = 0; i < 3; i++) { edt(() -> null); }

        edt(() -> {
            tabs.setSelectedIndex(1);
            final Component saved = tabs.getSelectedComponent();
            checkbox(saved, "Select Assignment").setSelected(true);
            checkbox(saved, "Select Quiz 3").setSelected(true);
            button(saved, "Use as references").doClick(0);

            assertEquals("Saved", tabs.getTitleAt(tabs.getSelectedIndex()));
            final JLabel status = find(saved, JLabel.class,
                    label -> "Reference status".equals(label.getAccessibleContext().getAccessibleName()));
            assertNotNull(status, "Reference status label not found");

            assertTrue(checkbox(saved, "Select Assignment").isSelected());   // both stay checked
            assertTrue(checkbox(saved, "Select Quiz 3").isSelected());

            final Component questions = find(tabs.getComponentAt(0), JSplitPane.class).getRightComponent();
            assertTrue(find(questions, JCheckBox.class, box -> "Assignment".equals(box.getText())).isSelected());
            return null;
        });
    }

    private static CourseBrowseGateway canvas() {
        return new CourseBrowseGateway() {
            @Override
            public Home readHome(long courseId) {
                return new Home(new Course(courseId, "Design", "DES42"), "wiki", COURSE, null, null,
                        List.of(new CourseNavigation.Tab("pages", "Pages", CourseNavigation.Section.PAGES,
                                ORIGIN.resolve("/courses/42/pages"))), "");
            }

            @Override
            public PageContent readCoursePage(long courseId, String slug) {
                throw new AssertionError("Saving a directory item should not open it.");
            }

            @Override
            public CourseNavigation.Listing listSection(long courseId, CourseNavigation.Section section) {
                assertEquals(CourseNavigation.Section.PAGES, section);
                return new CourseNavigation.Listing(
                        List.of(new CourseNavigation.Entry("Lecture notes", 0, 0, CATALOG_PAGE)), List.of());
            }

            @Override
            public CourseNavigation.Listing listModuleItems(long courseId, long moduleId) {
                throw new AssertionError("No module should be loaded.");
            }
        };
    }

    private static McpToolGateway tools() {
        return new McpToolGateway() {
            private final Map<String, Object> reference = Map.of("id", "assignment", "course_id", 42,
                    "title", "Assignment", "type", "PAGE", "source_url", CITED_PAGE.toString(),
                    "locations", List.of("Pages"));

            @Override
            public List<Map<String, Object>> listTools() {
                return List.of();
            }

            @Override
            public Map<String, Object> callTool(String name, Map<String, Object> arguments) {
                if ("list_content".equals(name)) {
                    return Map.of("items", List.of(reference), "warnings", List.of());
                }
                if ("read_content".equals(name)) {
                    return Map.of("resource", reference, "text", "The assignment is due Friday.");
                }
                throw new AssertionError("Unexpected tool " + name);
            }
        };
    }

    private static <T> T edt(Callable<T> action) throws Exception {
        final var task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static JButton button(Component root, String text) {
        return find(root, JButton.class, button -> text.equals(button.getText()));
    }

    private static JCheckBox checkbox(Component root, String name) {
        return find(root, JCheckBox.class, box -> name.equals(box.getAccessibleContext().getAccessibleName()));
    }

    private static JLabel label(Component root, String text) {
        return find(root, JLabel.class, label -> text.equals(label.getText()));
    }

    private static <T extends Component> T find(Component root, Class<T> type) {
        return find(root, type, component -> true);
    }

    private static <T extends Component> T find(Component root, Class<T> type, java.util.function.Predicate<T> match) {
        if (type.isInstance(root) && match.test(type.cast(root))) {
            return type.cast(root);
        }
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                final T found = find(child, type, match);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
