package view;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import data_access.local.LocalSavedResourceGateway;
import interface_adapter.saved_resources.SavedReferenceHandoff;
import interface_adapter.saved_resources.SavedResourceViewData;
import interface_adapter.saved_resources.SavedResourcesController;
import interface_adapter.saved_resources.SavedResourcesPresenter;
import interface_adapter.saved_resources.SavedResourcesViewModel;
import use_case.saved_resources.RemoveSavedResourceInteractor;
import use_case.saved_resources.UpdateSavedNoteInteractor;
import use_case.saved_resources.ViewSavedResourcesInteractor;

class SavedResourcesViewTest {
    private static final SavedResourceViewData PAGE = new SavedResourceViewData("1", "Assignment",
            URI.create("https://canvas.example.edu/courses/42/pages/assignment"), 42L, "Design", "");
    private static final SavedResourceViewData PDF = new SavedResourceViewData("2", "Study guide",
            URI.create("https://canvas.example.edu/courses/42/files/7"), 42L, "Design", "");

    @TempDir
    Path temporary;

    @Test
    void sendsCheckedItemsAndKeepsThemSelectedWhenUsed() throws Exception {
        final List<List<SavedResourceViewData>> sent = new ArrayList<>();
        final var model = new SavedResourcesViewModel();
        final var view = edt(() -> new SavedResourcesView(controller(model), model, selected -> {
            sent.add(selected);
            return new SavedReferenceHandoff.Outcome(true, "Saved references selected in Course questions.");
        }));
        edt(() -> {
            model.setState(new SavedResourcesViewModel.State(List.of(PAGE, PDF), true, ""));
            final JButton use = button(view, "Use as references");
            assertFalse(use.isEnabled());

            checkbox(view, "Select Assignment").setSelected(true);
            checkbox(view, "Select Study guide").setSelected(true);
            assertTrue(use.isEnabled());
            use.doClick(0);

            assertEquals(1, sent.size());
            final var items = sent.get(0);
            assertEquals(List.of("Assignment", "Study guide"), map(items, SavedResourceViewData::getTitle));
            assertEquals(List.of(PAGE.getSourceUrl(), PDF.getSourceUrl()),
                    map(items, SavedResourceViewData::getSourceUrl));
            assertEquals(List.of(42L, 42L), map(items, SavedResourceViewData::getCourseId));
            assertNotNull(label(view, "Saved references selected in Course questions."));

            // Using the selection keeps it, so the same items can be sent again.
            assertTrue(checkbox(view, "Select Assignment").isSelected());
            assertTrue(checkbox(view, "Select Study guide").isSelected());
            assertTrue(button(view, "Use as references").isEnabled());
            assertNotNull(label(view, "2 selected"));
            return null;
        });
    }

    @Test
    void keepsTheSelectionWhenNothingIsUsedAndAcrossSearches() throws Exception {
        final var model = new SavedResourcesViewModel();
        final var view = edt(() -> new SavedResourcesView(controller(model), model, selected ->
                new SavedReferenceHandoff.Outcome(false, "Open a course in Browse course first.")));
        edt(() -> {
            model.setState(new SavedResourcesViewModel.State(List.of(PAGE, PDF), true, ""));
            checkbox(view, "Select Assignment").setSelected(true);
            button(view, "Use as references").doClick(0);
            assertNotNull(label(view, "Open a course in Browse course first."));
            assertTrue(checkbox(view, "Select Assignment").isSelected());

            // A search hides Assignment, but it stays selected.
            model.setState(new SavedResourcesViewModel.State(List.of(PDF), true, ""));
            assertTrue(button(view, "Use as references").isEnabled());
            assertNotNull(label(view, "1 selected"));

            model.setState(new SavedResourcesViewModel.State(List.of(PAGE, PDF), true, ""));
            assertTrue(checkbox(view, "Select Assignment").isSelected());
            return null;
        });
    }

    private SavedResourcesController controller(SavedResourcesViewModel model) {
        final var gateway = new LocalSavedResourceGateway(temporary.resolve("saved.json"));
        final var presenter = new SavedResourcesPresenter(model);
        return new SavedResourcesController(new ViewSavedResourcesInteractor(gateway, presenter),
                new RemoveSavedResourceInteractor(gateway, presenter),
                new UpdateSavedNoteInteractor(gateway, presenter),
                Runnable::run, presenter::searchRejected, presenter::removeRejected, presenter::noteRejected);
    }

    private static <T, R> List<R> map(List<T> items, java.util.function.Function<T, R> f) {
        return items.stream().map(f).collect(Collectors.toList());
    }

    private static <T> T edt(Callable<T> action) throws Exception {
        final var task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static JButton button(Component root, String text) {
        return find(root, JButton.class, b -> text.equals(b.getText()));
    }

    private static JCheckBox checkbox(Component root, String name) {
        return find(root, JCheckBox.class, b -> name.equals(b.getAccessibleContext().getAccessibleName()));
    }

    private static JLabel label(Component root, String text) {
        return find(root, JLabel.class, l -> text.equals(l.getText()));
    }

    private static <T extends Component> T find(Component root, Class<T> type, Predicate<T> match) {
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
