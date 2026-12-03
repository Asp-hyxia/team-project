package view;

import interface_adapter.course_question.CourseQuestionController;
import interface_adapter.course_question.CourseQuestionPresenter;
import interface_adapter.course_question.CourseQuestionViewModel;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import use_case.question_answering.CourseQuestionInputBoundary;
import use_case.question_answering.CourseQuestionInputData;
import use_case.question_answering.CourseQuestionOutputBoundary.Reference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourseQuestionViewTest {
    private static final String URL = "https://canvas.example.edu/courses/42/pages/assignment";

    @Test
    void rightClickingACitationOffersOpenAndSave() throws Exception {
        List<String> saved = new ArrayList<>();
        var model = new CourseQuestionViewModel();
        var presenter = new CourseQuestionPresenter(model);
        var reference = new Reference("assignment", "Assignment", URL);
        CourseQuestionInputBoundary interactor = new CourseQuestionInputBoundary() {
            @Override public void loadCatalog(long courseId) {
                presenter.presentCatalog(List.of(reference), List.of());
            }
            @Override public void ask(CourseQuestionInputData input) {
                presenter.presentAnswer("Submit it on Friday.", List.of(reference));
            }
            @Override public int referenceCount(long courseId, List<String> selectedContentIds) {
                return selectedContentIds.size();
            }
        };
        var controller = new CourseQuestionController(interactor, Runnable::run, presenter);
        var view = edt(() -> new CourseQuestionView(controller, model, 42, "Course questions",
                (title, url) -> saved.add(title + " " + url)));
        edt(() -> {
            find(view, JTextArea.class).setText("When is it due?");
            JButton send = button(view, "Send");
            assertNotNull(send);
            assertTrue(send.isEnabled());
            send.doClick(0);
            return null;
        });
        edt(() -> {
            ConversationPane pane = find(view, ConversationPane.class);
            String text = pane.getDocument().getText(0, pane.getDocument().getLength());
            int source = text.indexOf(URL);
            assertTrue(source >= 0, text);

            JPopupMenu menu = view.citationMenu(source + 3);
            assertNotNull(menu);
            assertEquals("Open link", ((JMenuItem) menu.getComponent(0)).getText());
            JMenuItem save = (JMenuItem) menu.getComponent(1);
            assertEquals("Save to Saved", save.getText());
            save.doClick(0);
            assertEquals(List.of("Assignment " + URL), saved);

            assertNotNull(view.citationMenu(text.indexOf("Assignment", text.indexOf("Sources:"))));
            assertNull(view.citationMenu(text.indexOf("Friday")));
            return null;
        });
    }

    private static <T> T edt(Callable<T> action) throws Exception {
        var task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static JButton button(Component root, String text) {
        return find(root, JButton.class, button -> text.equals(button.getText()));
    }

    private static <T extends Component> T find(Component root, Class<T> type) {
        return find(root, type, component -> true);
    }

    private static <T extends Component> T find(Component root, Class<T> type,
                                                java.util.function.Predicate<T> match) {
        if (type.isInstance(root) && match.test(type.cast(root))) { return type.cast(root); }
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                T found = find(child, type, match);
                if (found != null) { return found; }
            }
        }
        return null;
    }
}
