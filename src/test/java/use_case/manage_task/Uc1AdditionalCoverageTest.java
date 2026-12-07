package use_case.manage_task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import data_access.InMemoryTaskRepository;
import entity.Task;

/** Exercises UC1 failure and import cases not covered by the standard tests. */
class Uc1AdditionalCoverageTest {
    private static final URI SOURCE = URI.create(
            "https://q.utoronto.ca/courses/1/assignments/2");

    private static final class Capture implements ManageTaskOutputBoundary {
        private ManageTaskOutputData output;
        private Failure failure;

        @Override
        public void present(ManageTaskOutputData data) {
            output = data;
            failure = null;
        }

        @Override
        public void presentFailure(Failure reason) {
            output = null;
            failure = reason;
        }
    }

    /** A normal in-memory DAO except that task-list retrieval fails. */
    private static final class ReadFailureRepository implements TaskRepository {
        private final InMemoryTaskRepository backing = new InMemoryTaskRepository();

        @Override
        public void save(Task task) {
            backing.save(task);
        }

        @Override
        public Optional<Task> findById(String id) {
            return backing.findById(id);
        }

        @Override
        public List<Task> findAll() throws TaskStorageException {
            throw new TaskStorageException("Simulated disk read failure");
        }

        @Override
        public Optional<Task> findByImportKey(String key) {
            return backing.findByImportKey(key);
        }

        @Override
        public Optional<Task> findByDeadlineId(String id) {
            return backing.findByDeadlineId(id);
        }

        @Override
        public boolean deleteById(String id) {
            return backing.deleteById(id);
        }
    }

    @Test
    void listReportsCheckedStorageFailure() {
        final Capture capture = new Capture();
        final ManageTaskInteractor interactor = new ManageTaskInteractor(
                new ReadFailureRepository(), capture);

        interactor.execute(ManageTaskInputData.list());

        assertEquals(ManageTaskOutputBoundary.Failure.STORAGE_ERROR, capture.failure);
        assertNull(capture.output);
    }

    @Test
    void importCanUseOnlyConfirmedDeadlineId() {
        final Capture capture = new Capture();
        final ManageTaskInteractor interactor = new ManageTaskInteractor(
                new InMemoryTaskRepository(), capture);

        interactor.execute(ManageTaskInputData.importTask(
                "Submit assignment", null, null, SOURCE, null, "deadline-17"));

        assertNull(capture.failure);
        assertEquals(ManageTaskOutputData.Outcome.CREATED, capture.output.outcome);
        assertEquals(1, capture.output.tasks.size());
        assertNull(capture.output.tasks.get(0).getImportKey());
        assertEquals("deadline-17", capture.output.tasks.get(0).getDeadlineId());
    }

    @Test
    void importRejectsIdentifiersPointingToDifferentTasks() {
        final InMemoryTaskRepository repository = new InMemoryTaskRepository();
        repository.save(new Task(
                "task-by-key", "Task one", false, null, null,
                SOURCE, "shared-key", null));
        repository.save(new Task(
                "task-by-deadline", "Task two", false, null, null,
                SOURCE, "other-key", "shared-deadline"));
        final Capture capture = new Capture();
        final ManageTaskInteractor interactor = new ManageTaskInteractor(
                repository, capture);

        interactor.execute(ManageTaskInputData.importTask(
                "Ambiguous import", null, null, SOURCE,
                "shared-key", "shared-deadline"));

        assertEquals(ManageTaskOutputBoundary.Failure.INVALID_INPUT, capture.failure);
        assertEquals(2, repository.findAll().size());
    }

    @Test
    void handoffTurnsUnexpectedRepositoryRuntimeFailureIntoStorageFailure() {
        final InMemoryTaskRepository repository = new InMemoryTaskRepository() {
            @Override
            public Optional<Task> findByImportKey(String key) {
                throw new IllegalStateException("Simulated unexpected DAO failure");
            }
        };
        final TaskHandoffInteractor handoff = new TaskHandoffInteractor(repository);
        final TaskImportRequest request = new TaskImportRequest(
                "Read assignment", null, null, SOURCE,
                "uc5:course1:assignment2", null);

        final TaskImportResult result = handoff.importTask(request);

        assertEquals(TaskImportResult.Status.FAILED, result.getStatus());
        assertEquals(ManageTaskOutputBoundary.Failure.STORAGE_ERROR,
                result.getFailure());
    }
}
