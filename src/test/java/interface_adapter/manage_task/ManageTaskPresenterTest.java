package interface_adapter.manage_task;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import entity.Task;
import use_case.manage_task.ManageTaskOutputBoundary;
import use_case.manage_task.ManageTaskOutputData;

class ManageTaskPresenterTest {
    @Test
    void transformsTasksIntoDisplayRows() {
        final ManageTaskViewModel model = new ManageTaskViewModel();
        final ManageTaskPresenter presenter = new ManageTaskPresenter(model);
        final Task task = new Task("1", "Submit report", true,
                LocalDate.of(2026, 12, 4), null, null, null, null, "STA237");

        presenter.present(new ManageTaskOutputData(
                ManageTaskOutputData.Outcome.LISTED, null, List.of(task)));

        assertEquals("Tasks loaded.", model.getState().message);
        assertEquals(1, model.getState().tasks.size());
        assertEquals("Submit report", model.getState().tasks.get(0).title);
        assertEquals("STA237", model.getState().tasks.get(0).courseCode);
        assertTrue(model.getState().tasks.get(0).completed);
        assertEquals("2026-12-04", model.getState().tasks.get(0).due);
    }

    @Test
    void storageFailureDoesNotDisplayStaleTasks() {
        final ManageTaskViewModel model = new ManageTaskViewModel();
        final ManageTaskPresenter presenter = new ManageTaskPresenter(model);
        presenter.present(new ManageTaskOutputData(
                ManageTaskOutputData.Outcome.CREATED, "1",
                List.of(new Task("1", "Task"))));

        presenter.presentFailure(ManageTaskOutputBoundary.Failure.STORAGE_ERROR);

        assertTrue(model.getState().tasks.isEmpty());
        assertTrue(model.getState().message.contains("could not"));
    }
}
