package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

import entity.CourseResource;
import interface_adapter.course_question.CourseQuestionController;
import interface_adapter.course_question.CourseQuestionPresenter;
import interface_adapter.course_question.CourseQuestionViewModel.SavedReference;
import interface_adapter.course_question.CourseQuestionViewModel;
import use_case.find_resources.ResourceListing;
import use_case.question_answering.CourseContentGateway;
import use_case.question_answering.CourseQuestionInputBoundary;
import use_case.question_answering.CourseQuestionInputData;
import use_case.question_answering.CourseQuestionInteractor;
import use_case.question_answering.CourseQuestionOutputBoundary.Reference;
import use_case.question_answering.PdfReferenceGateway;
import use_case.question_answering.SavedReferenceSelection;

class CourseQuestionViewTest {
    private static final String URL = "https://canvas.example.edu/courses/42/pages/assignment";

    @Test
    void savedReferencesArePreselectedAndReadOnlyWhenTheStudentSends() throws Exception {
        final var page = new CourseResource("assignment", 42, "Assignment", CourseResource.Type.PAGE, URI.create(URL));
        final var pdf = new CourseResource("file/7", 42, "Study guide", CourseResource.Type.FILE,
                URI.create("https://canvas.example.edu/courses/42/files/7"), List.of(), "application/pdf");
        final var reads = new ArrayList<String>();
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

        final var model = new CourseQuestionViewModel();
        final var presenter = new CourseQuestionPresenter(model);
        final var interactor = new CourseQuestionInteractor(new Catalog(), prompt -> {
            final String context = String.join("\n", prompt.getUserParts());
            assertTrue(context.contains("The assignment is due Friday."));
            assertTrue(context.contains("Review chapters one and two."));
            return "Read both sources.";
        }, course -> List.of("assignment"), presenter);
        final var controller = new CourseQuestionController(interactor, Runnable::run, presenter);
        final var view = edt(() -> new CourseQuestionView(controller, model, 42, "Course questions"));

        edt(() -> {
            final var selection = view.selectSavedReferences(List.of(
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
            final var document = find(view, ConversationPane.class).getDocument();
            final String text = document.getText(0, document.getLength());
            assertTrue(text.contains("Read both sources."));
            assertTrue(text.contains(page.getSourceUrl().toString()));
            assertTrue(text.contains(pdf.getSourceUrl().toString()));
            return null;
        });
    }

    @Test
    void rightClickingACitationOffersOpenAndSave() throws Exception {
        final List<String> saved = new ArrayList<>();
        final var model = new CourseQuestionViewModel();
        final var presenter = new CourseQuestionPresenter(model);
        final var reference = new Reference("assignment", "Assignment", URL);
        final CourseQuestionInputBoundary interactor = new CourseQuestionInputBoundary() {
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
        final var controller = new CourseQuestionController(interactor, Runnable::run, presenter);
        final var view = edt(() -> new CourseQuestionView(controller, model, 42, "Course questions",
                (title, url) -> saved.add(title + " " + url)));
        edt(() -> {
            find(view, JTextArea.class).setText("When is it due?");
            final JButton send = button(view, "Send");
            assertNotNull(send);
            assertTrue(send.isEnabled());
            send.doClick(0);
            return null;
        });
        edt(() -> {
            final ConversationPane pane = find(view, ConversationPane.class);
            final String text = pane.getDocument().getText(0, pane.getDocument().getLength());
            final int source = text.indexOf(URL);
            assertTrue(source >= 0, text);

            final JPopupMenu menu = view.citationMenu(source + 3);
            assertNotNull(menu);
            assertEquals("Open link", ((JMenuItem) menu.getComponent(0)).getText());
            final JMenuItem save = (JMenuItem) menu.getComponent(1);
            assertEquals("Save to Saved", save.getText());
            save.doClick(0);
            assertEquals(List.of("Assignment " + URL), saved);

            assertNotNull(view.citationMenu(text.indexOf("Assignment", text.indexOf("Sources:"))));
            assertNull(view.citationMenu(text.indexOf("Friday")));
            return null;
        });
    }

    private static <T> T edt(Callable<T> action) throws Exception {
        final var task = new FutureTask<>(action);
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
