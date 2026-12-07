
package data_access;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import entity.Task;

class InMemoryTaskRepositoryTest {

    @Test
    void saveAndFindTask() throws Exception {
        final InMemoryTaskRepository repo =
                new InMemoryTaskRepository();

        final Task task = new Task("1", "Study CSC207");
        repo.save(task);

        assertEquals(task, repo.findById("1").orElseThrow());
        assertEquals(1, repo.findAll().size());
    }

    @Test
    void updateTask() throws Exception {
        final InMemoryTaskRepository repo =
                new InMemoryTaskRepository();

        final Task task = new Task("1", "Study CSC207");
        repo.save(task);

        repo.save(task.withCompleted(true));

        assertTrue(repo.findById("1")
                .orElseThrow().isCompleted());

        assertEquals(1, repo.findAll().size());
    }

    @Test
    void deleteTask() throws Exception {
        final InMemoryTaskRepository repo =
                new InMemoryTaskRepository();

        repo.save(new Task("1", "Study CSC207"));

        assertTrue(repo.deleteById("1"));
        assertFalse(repo.deleteById("1"));
        assertTrue(repo.findAll().isEmpty());
    }

    @Test
    void findImportedTask() throws Exception {
        final InMemoryTaskRepository repo =
                new InMemoryTaskRepository();

        final Task task = new Task(
                "1",
                "Submit assignment",
                false,
                LocalDate.of(2026, 12, 4),
                null,
                URI.create("https://q.utoronto.ca/courses/1/assignments/2"),
                "assignment-2",
                "deadline-2"
        );

        repo.save(task);

        assertTrue(repo.findByImportKey(
                "assignment-2").isPresent());

        assertTrue(repo.findByDeadlineId(
                "deadline-2").isPresent());

        assertTrue(repo.findByImportKey(
                "different-key").isEmpty());
    }
}
