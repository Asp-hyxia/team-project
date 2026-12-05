package view;

import interface_adapter.course_question.CourseQuestionController;
import interface_adapter.course_question.CourseQuestionPresenter;
import interface_adapter.course_question.CourseQuestionViewModel;
import interface_adapter.course_question.CourseQuestionViewModel.SavedReference;
import entity.CourseResource;
import java.awt.Component;
import java.awt.Container;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import use_case.find_resources.ResourceListing;
import use_case.question_answering.CourseContentGateway;
import use_case.question_answering.CourseQuestionInputBoundary;
import use_case.question_answering.CourseQuestionInputData;
import use_case.question_answering.CourseQuestionInteractor;
import use_case.question_answering.CourseQuestionOutputBoundary.Reference;
import use_case.question_answering.PdfReferenceGateway;
import use_case.question_answering.SavedReferenceSelection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourseQuestionViewTest {
    private static final String URL = "https://canvas.example.edu/courses/42/pages/assignment";

    @Test
    void savedReferencesArePreselectedAndReadOnlyWhenTheStudentSends() throws Exception {
        var page = new CourseResource("assignment", 42, "Assignment", CourseResource.Type.PAGE, URI.create(URL));
        var pdf = new CourseResource("file/7", 42, "Study guide", CourseResource.Type.FILE,
                URI.create("https://canvas.example.edu/courses/42/files/7"), List.of(), "application/pdf");
        var reads = new ArrayList<String>();
        class Catalog implements CourseContentGateway, PdfReferenceGateway {
            @Override public ResourceListing listContent(long courseId) {
                return new ResourceListing(List.of(page, pdf), List.of());
            }
            @Override public Page readContent(long courseId, String id) {
                reads.add(id);
                return new Page(page, "The assignment is due Friday.");
            }
            @Override public Pdf readPdf(long courseId, String id) {
                reads.add(id);
                return new Pdf(pdf, "Review chapters one and two.", new byte[]{1});
            }
        }
        var model = new CourseQuestionViewModel();
        var presenter = new CourseQuestionPresenter(model);
        var interactor = new CourseQuestionInteractor(new Catalog(), prompt -> {
            String context = String.join("\n", prompt.getUserParts());
            assertTrue(context.contains("The assignment is due Friday."));
            assertTrue(context.contains("Review chapters one and two."));
            return "Read both sources.";
        }, course -> List.of("assignment"), presenter);
        var controller = new CourseQuestionController(interactor, Runnable::run, presenter);
        var view = edt(() -> new CourseQuestionView(controller, model, 42, "Course questions"));

        edt(() -> {
            var selection = view.selectSavedReferences(List.of(
                    new SavedReference("Assignment", page.getSourceUrl(), null),
                    new SavedReference("Study guide", pdf.getSourceUrl(), 42L)));
            assertEquals(List.of("assignment", "file/7"), selection.referenceIds);
            assertTrue(find(view, JCheckBox.class, box -> "Assignment".equals(box.getText())).isSelected());
            assertTrue(find(view, JCheckBox.class, box -> "Study guide".equals(box.getText())).isSelected());
            assertTrue(reads.isEmpty());

            find(view, JTextArea.class).setText("What should I study?");
            button(view, "Send").doClick(0);
            assertEquals(List.of("assignment", "file/7"), reads);
            return null;
        });
        edt(() -> {
            var document = find(view, ConversationPane.class).getDocument();
            String text = document.getText(0, document.getLength());
            assertTrue(text.contains("Read both sources."));
            assertTrue(text.contains(page.getSourceUrl().toString()));
            assertTrue(text.contains(pdf.getSourceUrl().toString()));
            return null;
        });
    }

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
            @Override public SavedReferenceSelection selectSavedReferences(long courseId, List<String> selectedIds,
                    List<SavedReferenceSelection.Source> saved) {
                throw new AssertionError("This test does not select saved references.");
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
