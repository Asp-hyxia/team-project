
package data_access;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import entity.Task;
import use_case.manage_task.TaskStorageException;

class JsonTaskRepositoryTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void newRepositoryStartsEmpty() throws Exception {
        final Path file = temporaryDirectory.resolve("tasks.json");

        final JsonTaskRepository repo =
                new JsonTaskRepository(file);

        assertTrue(repo.findAll().isEmpty());
        assertTrue(repo.findById("missing").isEmpty());
    }

    @Test
    void savesAndLoadsAfterRestart() throws Exception {
        final Path file = temporaryDirectory.resolve("tasks.json");

        final JsonTaskRepository first =
                new JsonTaskRepository(file);

        final Task task = new Task("1", "Study CSC207");
        first.save(task.withCompleted(true));

        // Simulates reopening the application.
        final JsonTaskRepository reopened =
                new JsonTaskRepository(file);

        assertEquals(1, reopened.findAll().size());

        final Task restored = reopened.findById("1")
                .orElseThrow();

        assertEquals("Study CSC207",
                restored.getTitle());
        assertTrue(restored.isCompleted());
    }

    @Test
    void persistsImportedDeadline() throws Exception {
        final Path file = temporaryDirectory.resolve("tasks.json");

        final URI source = URI.create(
                "https://q.utoronto.ca/courses/1/assignments/2");

        final Task task = new Task(
                "task-1",
                "Submit assignment",
                false,
                LocalDate.of(2026, 12, 4),
                null,
                source,
                "import-2",
                "deadline-2",
                "STA237");

        new JsonTaskRepository(file).save(task);

        final JsonTaskRepository reopened =
                new JsonTaskRepository(file);

        final Task restored = reopened
                .findByImportKey("import-2")
                .orElseThrow();

        assertEquals(task.getDueDate(),
                restored.getDueDate());
        assertEquals(source, restored.getSourceUrl());
        assertEquals("deadline-2",
                restored.getDeadlineId());
        assertEquals("STA237", restored.getCourseCode());

        assertTrue(reopened
                .findByDeadlineId("deadline-2")
                .isPresent());
    }

    @Test
    void preservesExactDeadlineTime() throws Exception {
        final Path file = temporaryDirectory.resolve("tasks.json");

        final Instant due = Instant.parse(
                "2026-12-04T22:00:00Z");

        final Task task = new Task(
                "1", "Timed task", false,
                null, due, null, null, null);

        new JsonTaskRepository(file).save(task);

        final Task restored = new JsonTaskRepository(file)
                .findById("1").orElseThrow();

        assertEquals(due, restored.getDueAt());
        assertNull(restored.getDueDate());
    }

    @Test
    void deletesTaskPermanently() throws Exception {
        final Path file = temporaryDirectory.resolve("tasks.json");

        final JsonTaskRepository first =
                new JsonTaskRepository(file);

        first.save(new Task("1", "Temporary task"));

        assertTrue(first.deleteById("1"));
        assertFalse(first.deleteById("1"));

        final JsonTaskRepository reopened =
                new JsonTaskRepository(file);

        assertTrue(reopened.findAll().isEmpty());
    }

    @Test
    void separateInstancesSeeLatestChanges()
            throws Exception {

        final Path file = temporaryDirectory.resolve("tasks.json");

        final JsonTaskRepository first =
                new JsonTaskRepository(file);
        final JsonTaskRepository second =
                new JsonTaskRepository(file);

        first.save(new Task("1", "First task"));
        second.save(new Task("2", "Second task"));

        assertEquals(2, first.findAll().size());

        final JsonTaskRepository reopened =
                new JsonTaskRepository(file);

        assertEquals(2, reopened.findAll().size());
    }

    @Test
    void corruptFileIsNotSilentlyOverwritten()
            throws Exception {

        final Path file = temporaryDirectory.resolve("tasks.json");

        final String invalid = "{ invalid JSON";
        Files.writeString(file, invalid);

        final JsonTaskRepository repo =
                new JsonTaskRepository(file);

        assertThrows(TaskStorageException.class,
                repo::findAll);

        assertThrows(TaskStorageException.class,
                () -> repo.save(
                        new Task("1", "New task")));

        // Existing damaged data is preserved for recovery.
        assertEquals(invalid, Files.readString(file));
    }
}
