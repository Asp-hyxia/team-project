
package use_case.deadline_briefing;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import entity.Task;
import use_case.manage_task.ManageTaskOutputBoundary;
import use_case.manage_task.TaskImportRequest;
import use_case.manage_task.TaskImportResult;

class DeadlineTaskImportInteractorTest {

    private static final String DEADLINE_ID =
            "canvas:assignment:123";

    private static final URI SOURCE_URL =
            URI.create(
                    "https://q.utoronto.ca/courses/1/assignments/123"
            );

    private static final Instant DUE_AT =
            Instant.parse("2026-12-10T23:00:00Z");

    // Fake UC1 boundary
    private static class FakeTaskHandoff
            implements DeadlineTaskGateway {

        private TaskImportRequest receivedRequest;

        private TaskImportResult result =
                TaskImportResult.created("task-1");

        private int importCalls;

        @Override
        public TaskImportResult importTask(
                TaskImportRequest request) {

            receivedRequest = request;
            importCalls++;

            return result;
        }

        @Override
        public List<Task> listPersonalTasks() {
            return List.of();
        }
    }

    // Fake UC6 Presenter
    private static class TestPresenter
            implements DeadlineTaskImportOutputBoundary {

        private String createdTaskId;
        private String existingTaskId;
        private String errorMessage;

        @Override
        public void prepareSuccessView(String taskId) {
            createdTaskId = taskId;
        }

        @Override
        public void prepareAlreadyExistsView(String taskId) {
            existingTaskId = taskId;
        }

        @Override
        public void prepareFailView(String errorMessage) {
            this.errorMessage = errorMessage;
        }
    }

    private DeadlineTaskImportInputData validInput() {

        return new DeadlineTaskImportInputData(
                "Finish CSC207 project",
                "CSC207",
                null,
                DUE_AT,
                SOURCE_URL,
                DEADLINE_ID
        );
    }

    // Successful import
    @Test
    void testSuccessfulImport() {

        final FakeTaskHandoff handoff = new FakeTaskHandoff();
        final TestPresenter presenter = new TestPresenter();

        final DeadlineTaskImportInteractor interactor =
                new DeadlineTaskImportInteractor(
                        handoff, presenter
                );

        interactor.execute(validInput());

        assertEquals(1, handoff.importCalls);
        assertEquals("task-1", presenter.createdTaskId);
        assertNull(presenter.existingTaskId);
        assertNull(presenter.errorMessage);
    }

    // Verify all data passed to UC1
    @Test
    void testImportRequestContainsCorrectData() {

        final FakeTaskHandoff handoff = new FakeTaskHandoff();
        final TestPresenter presenter = new TestPresenter();

        final DeadlineTaskImportInteractor interactor =
                new DeadlineTaskImportInteractor(
                        handoff, presenter
                );

        interactor.execute(validInput());

        final TaskImportRequest request =
                handoff.receivedRequest;

        assertNotNull(request);

        assertEquals(
                "Finish CSC207 project",
                request.title
        );

        assertEquals("CSC207", request.courseCode);
        assertEquals(DUE_AT, request.dueAt);
        assertNull(request.dueDate);
        assertEquals(SOURCE_URL, request.sourceUrl);
        assertEquals(DEADLINE_ID, request.deadlineId);

        assertEquals(
                "uc6:" + DEADLINE_ID,
                request.importKey
        );
    }

    // Duplicate import
    @Test
    void testAlreadyExistingTask() {

        final FakeTaskHandoff handoff = new FakeTaskHandoff();

        handoff.result =
                TaskImportResult.alreadyExists("existing-task");

        final TestPresenter presenter = new TestPresenter();

        final DeadlineTaskImportInteractor interactor =
                new DeadlineTaskImportInteractor(
                        handoff, presenter
                );

        interactor.execute(validInput());

        assertEquals(1, handoff.importCalls);
        assertEquals(
                "existing-task",
                presenter.existingTaskId
        );

        assertNull(presenter.createdTaskId);
        assertNull(presenter.errorMessage);
    }

    // UC1 storage failure
    @Test
    void testImportFailure() {

        final FakeTaskHandoff handoff = new FakeTaskHandoff();

        handoff.result = TaskImportResult.failed(
                ManageTaskOutputBoundary.Failure.STORAGE_ERROR
        );

        final TestPresenter presenter = new TestPresenter();

        final DeadlineTaskImportInteractor interactor =
                new DeadlineTaskImportInteractor(
                        handoff, presenter
                );

        interactor.execute(validInput());

        assertEquals(1, handoff.importCalls);
        assertNull(presenter.createdTaskId);
        assertNull(presenter.existingTaskId);

        assertEquals(
                "Unable to add task to To Do.",
                presenter.errorMessage
        );
    }

    // Unexpected gateway exception
    @Test
    void testUnexpectedImportException() {

        final FakeTaskHandoff handoff = new FakeTaskHandoff() {

            @Override
            public TaskImportResult importTask(
                    TaskImportRequest request) {

                throw new IllegalStateException(
                        "Storage unavailable"
                );
            }
        };

        final TestPresenter presenter = new TestPresenter();

        final DeadlineTaskImportInteractor interactor =
                new DeadlineTaskImportInteractor(
                        handoff, presenter
                );

        interactor.execute(validInput());

        assertNull(presenter.createdTaskId);
        assertNull(presenter.existingTaskId);

        assertEquals(
                "Unable to import task.",
                presenter.errorMessage
        );
    }

    // Date-only task
    @Test
    void testDateOnlyImport() {

        final LocalDate dueDate =
                LocalDate.of(2026, 12, 10);

        final FakeTaskHandoff handoff = new FakeTaskHandoff();
        final TestPresenter presenter = new TestPresenter();

        final DeadlineTaskImportInteractor interactor =
                new DeadlineTaskImportInteractor(
                        handoff, presenter
                );

        interactor.execute(
                new DeadlineTaskImportInputData(
                        "Review lecture",
                        "CSC207",
                        dueDate,
                        null,
                        SOURCE_URL,
                        DEADLINE_ID
                )
        );

        assertEquals(1, handoff.importCalls);

        assertEquals(
                dueDate,
                handoff.receivedRequest.dueDate
        );

        assertNull(handoff.receivedRequest.dueAt);
        assertNull(presenter.errorMessage);
    }

    @Test
    void testNullInput() {

        assertInvalidInput(
                null,
                "Invalid deadline."
        );
    }

    @Test
    void testBlankTitle() {

        assertInvalidInput(
                new DeadlineTaskImportInputData(
                        "",
                        "CSC207",
                        null,
                        DUE_AT,
                        SOURCE_URL,
                        DEADLINE_ID
                ),
                "Invalid deadline."
        );
    }

    @Test
    void testMissingDeadlineId() {

        assertInvalidInput(
                new DeadlineTaskImportInputData(
                        "Finish project",
                        "CSC207",
                        null,
                        DUE_AT,
                        SOURCE_URL,
                        null
                ),
                "Invalid deadline."
        );
    }

    @Test
    void testMissingDueDate() {

        assertInvalidInput(
                new DeadlineTaskImportInputData(
                        "Finish project",
                        "CSC207",
                        null,
                        null,
                        SOURCE_URL,
                        DEADLINE_ID
                ),
                "Invalid due date."
        );
    }

    @Test
    void testConflictingDueDates() {

        assertInvalidInput(
                new DeadlineTaskImportInputData(
                        "Finish project",
                        "CSC207",
                        LocalDate.of(2026, 12, 10),
                        DUE_AT,
                        SOURCE_URL,
                        DEADLINE_ID
                ),
                "Invalid due date."
        );
    }

    private void assertInvalidInput(
            DeadlineTaskImportInputData input,
            String expectedError) {

        final FakeTaskHandoff handoff = new FakeTaskHandoff();
        final TestPresenter presenter = new TestPresenter();

        final DeadlineTaskImportInteractor interactor =
                new DeadlineTaskImportInteractor(
                        handoff, presenter
                );

        interactor.execute(input);

        assertEquals(0, handoff.importCalls);
        assertNull(handoff.receivedRequest);
        assertNull(presenter.createdTaskId);
        assertNull(presenter.existingTaskId);

        assertEquals(
                expectedError,
                presenter.errorMessage
        );
    }
}
