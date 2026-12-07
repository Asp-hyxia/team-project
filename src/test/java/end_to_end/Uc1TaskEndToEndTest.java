package end_to_end;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import data_access.JsonTaskRepository;
import entity.Task;
import interface_adapter.manage_task.ManageTaskController;
import interface_adapter.manage_task.ManageTaskPresenter;
import interface_adapter.manage_task.ManageTaskViewModel;
import use_case.manage_task.ManageTaskInteractor;
import use_case.manage_task.TaskHandoffInputBoundary;
import use_case.manage_task.TaskHandoffInteractor;
import use_case.manage_task.TaskImportRequest;
import use_case.manage_task.TaskImportResult;
import view.ManageTaskView;

/**
 * UC1 acceptance tests: real JSON persistence, use-case handoffs and Swing.
 * Simulates UC5/UC6 requests; does not call Canvas or live UC5/UC6 screens.
 */
class Uc1TaskEndToEndTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void importedDeadlineAppearsInSwingAndSurvivesRestartAndEdits()
            throws Exception {
        final Path file = temporaryDirectory.resolve("tasks.json");
        final URI announcement = URI.create(
                "https://canvas.example.edu/courses/42/discussion_topics/7");
        final URI assignment = URI.create(
                "https://canvas.example.edu/courses/42/assignments/9");
        final LocalDate due = LocalDate.of(2026, 12, 12);

        final TaskImportRequest fromUc5 = new TaskImportRequest(
                "Submit group project", due, null, announcement,
                "uc5:course42:announcement7:project", "deadline-42-9", "STA237");
        final TaskImportRequest fromUc6 = new TaskImportRequest(
                "Project deadline", due, null, assignment,
                "uc6:course42:assignment9", "deadline-42-9");

        final TaskHandoffInputBoundary handoff = new TaskHandoffInteractor(
                new JsonTaskRepository(file));
        final TaskImportResult created = handoff.importTask(fromUc5);
        final TaskImportResult duplicate = handoff.importTask(fromUc6);

        assertEquals(TaskImportResult.Status.CREATED, created.getStatus());
        assertEquals(TaskImportResult.Status.ALREADY_EXISTS, duplicate.getStatus());
        assertEquals(created.getTaskId(), duplicate.getTaskId());
        assertEquals(1, handoff.listPersonalTasks().size());

        // A fresh controller and Swing panel use the same JSON file.
        try (TaskScreen screen = new TaskScreen(file)) {
            assertEquals(1, screen.rowCount());
            assertEquals("STA237", screen.tableValue(0, 1));
            assertEquals("Submit group project", screen.tableValue(0, 2));
            assertEquals("2026-12-12", screen.tableValue(0, 3));
            assertEquals("Imported", screen.tableValue(0, 4));
            assertEquals("STA237", screen.model.getState().tasks.get(0).courseCode);
            assertEquals(announcement.toString(),
                    screen.model.getState().tasks.get(0).sourceUrl);

            screen.selectRow(0);
            screen.click("Complete");
            assertEquals(Boolean.TRUE, screen.tableValue(0, 0));
            assertTrue(new JsonTaskRepository(file)
                    .findById(created.getTaskId()).orElseThrow().isCompleted());
        }

        // Reopening storage keeps the same ID, due date and completion state.
        final TaskHandoffInputBoundary reopenedHandoff = new TaskHandoffInteractor(
                new JsonTaskRepository(file));
        assertEquals(TaskImportResult.Status.ALREADY_EXISTS,
                reopenedHandoff.importTask(fromUc5).getStatus());
        assertEquals(1, reopenedHandoff.listPersonalTasks().size());
        assertEquals(due, reopenedHandoff.listPersonalTasks().get(0).getDueDate());
        assertEquals("STA237", reopenedHandoff.listPersonalTasks().get(0).getCourseCode());

        try (TaskScreen screen = new TaskScreen(file)) {
            assertEquals(1, screen.rowCount());
            assertEquals(Boolean.TRUE, screen.tableValue(0, 0));
            screen.selectRow(0);
            screen.click("Reopen");
            assertEquals(Boolean.FALSE, screen.tableValue(0, 0));
            screen.selectRow(0);
            screen.click("Delete");
            assertEquals(0, screen.rowCount());
        }
        assertTrue(new JsonTaskRepository(file).findAll().isEmpty());
    }

    @Test
    void manuallyCreatedUndatedTaskSurvivesRestartAndIsReadableByUc6()
            throws Exception {
        final Path file = temporaryDirectory.resolve("tasks.json");

        try (TaskScreen screen = new TaskScreen(file)) {
            screen.enterTask("Review lecture notes", "");
            screen.click("Add task");
            assertEquals(1, screen.rowCount());
            assertEquals("", screen.tableValue(0, 1));
            assertEquals("Review lecture notes", screen.tableValue(0, 2));
            assertEquals("Not set", screen.tableValue(0, 3));
        }

        assertTrue(Files.exists(file));
        final TaskHandoffInputBoundary uc6Reader = new TaskHandoffInteractor(
                new JsonTaskRepository(file));
        final List<Task> snapshot = uc6Reader.listPersonalTasks();
        assertEquals(1, snapshot.size());
        assertNull(snapshot.get(0).getDueDate());
        assertNull(snapshot.get(0).getDueAt());
        assertFalse(snapshot.get(0).isCompleted());
        assertThrows(UnsupportedOperationException.class, snapshot::clear);

        try (TaskScreen reopenedScreen = new TaskScreen(file)) {
            assertEquals(1, reopenedScreen.rowCount());
            assertEquals("Review lecture notes",
                    reopenedScreen.tableValue(0, 2));
        }
    }

    /** Builds the real UC1 UI against a test-only JSON file. */
    private static final class TaskScreen implements AutoCloseable {
        private final ExecutorService worker = Executors.newSingleThreadExecutor();
        final ManageTaskViewModel model = new ManageTaskViewModel();
        final ManageTaskView view;
        final ManageTaskController controller;

        TaskScreen(Path file) throws Exception {
            final ManageTaskPresenter presenter = new ManageTaskPresenter(model);
            controller = new ManageTaskController(
                    new ManageTaskInteractor(new JsonTaskRepository(file), presenter),
                    worker, presenter::invalidInput, presenter::storageFailure);
            view = onEdt(() -> new ManageTaskView(controller, model));
            onEdt(() -> { controller.refresh(); return null; });
            awaitUi();
        }

        void enterTask(String title, String date) throws Exception {
            onEdt(() -> {
                final JTextField titleField = find(view, JTextField.class,
                        field -> "Task title".equals(
                                field.getAccessibleContext().getAccessibleName()));
                final JTextField dueField = find(view, JTextField.class,
                        field -> "Due date YYYY-MM-DD".equals(
                                field.getAccessibleContext().getAccessibleName()));
                assertNotNull(titleField);
                assertNotNull(dueField);
                titleField.setText(title);
                dueField.setText(date);
                return null;
            });
        }

        void click(String caption) throws Exception {
            onEdt(() -> {
                final JButton button = find(view, JButton.class,
                        candidate -> caption.equals(candidate.getText()));
                assertNotNull(button, "Missing button: " + caption);
                assertTrue(button.isEnabled(), "Disabled button: " + caption);
                button.doClick(0);
                return null;
            });
            awaitUi();
        }

        void selectRow(int row) throws Exception {
            onEdt(() -> {
                table().setRowSelectionInterval(row, row);
                return null;
            });
        }

        int rowCount() throws Exception {
            return onEdt(() -> table().getRowCount());
        }

        Object tableValue(int row, int column) throws Exception {
            return onEdt(() -> table().getValueAt(row, column));
        }

        private JTable table() {
            final JTable result = find(view, JTable.class, candidate -> true);
            assertNotNull(result);
            return result;
        }

        private void awaitUi() throws Exception {
            // Commands are queued on a single worker; this waits for completion.
            worker.submit(() -> { }).get(5, TimeUnit.SECONDS);
            // Presenter notifications reach Swing via invokeLater.
            onEdt(() -> null);
        }

        @Override
        public void close() throws Exception {
            awaitUi();
            worker.shutdownNow();
            assertTrue(worker.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    private static <T> T onEdt(Callable<T> operation) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) {
            return operation.call();
        }
        final FutureTask<T> task = new FutureTask<>(operation);
        SwingUtilities.invokeAndWait(task);
        return task.get(5, TimeUnit.SECONDS);
    }

    private static <T extends Component> T find(
            Component root, Class<T> type, Predicate<T> condition) {
        if (type.isInstance(root) && condition.test(type.cast(root))) {
            return type.cast(root);
        }
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                final T result = find(child, type, condition);
                if (result != null) {
                    return result;
                }
            }
        }
        return null;
    }
}
