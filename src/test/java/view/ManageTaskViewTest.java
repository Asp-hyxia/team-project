package view;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;

import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import data_access.InMemoryTaskRepository;
import interface_adapter.manage_task.ManageTaskController;
import interface_adapter.manage_task.ManageTaskPresenter;
import interface_adapter.manage_task.ManageTaskViewModel;
import use_case.manage_task.ManageTaskInteractor;

class ManageTaskViewTest {
    @Test
    void createCompleteReopenAndDeleteThroughSwing() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final ManageTaskViewModel model = new ManageTaskViewModel();
            final ManageTaskPresenter presenter = new ManageTaskPresenter(model);
            final ManageTaskController controller = new ManageTaskController(
                    new ManageTaskInteractor(new InMemoryTaskRepository(), presenter),
                    Runnable::run, presenter::invalidInput, presenter::storageFailure);
            final ManageTaskView view = new ManageTaskView(controller, model);
            controller.refresh();

            final JTextField title = find(view, JTextField.class);
            title.setText("Complete CSC207 project");
            findButton(view, "Add task").doClick(0);

            final JTable table = find(view, JTable.class);
            assertEquals(1, table.getRowCount());
            assertEquals("Complete CSC207 project", table.getValueAt(0, 2));
            table.setRowSelectionInterval(0, 0);

            findButton(view, "Complete").doClick(0);
            assertEquals(Boolean.TRUE, table.getValueAt(0, 0));
            findButton(view, "Reopen").doClick(0);
            assertEquals(Boolean.FALSE, table.getValueAt(0, 0));
            findButton(view, "Delete").doClick(0);
            assertEquals(0, table.getRowCount());
        });
    }

    private static JButton findButton(Component root, String label) {
        final JButton found = find(root, JButton.class, button -> label.equals(button.getText()));
        assertNotNull(found, "Missing button: " + label);
        return found;
    }

    private static <T extends Component> T find(Component root, Class<T> type) {
        return find(root, type, ignored -> true);
    }

    private static <T extends Component> T find(Component root, Class<T> type,
            java.util.function.Predicate<T> matches) {
        if (type.isInstance(root) && matches.test(type.cast(root))) {
            return type.cast(root);
        }
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                final T found = find(child, type, matches);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
