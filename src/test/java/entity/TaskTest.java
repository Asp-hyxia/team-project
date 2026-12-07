
package entity;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class TaskTest {

    @Test
    void createTask() {
        final Task task = new Task("1", "Finish assignment");

        assertEquals("1", task.getId());
        assertEquals("Finish assignment", task.getTitle());
        assertFalse(task.isCompleted());
        assertNull(task.getDueDate());
        assertNull(task.getSourceUrl());
    }

    @Test
    void completeAndReopenTask() {
        final Task original = new Task("1", "Study Java");

        final Task completed = original.withCompleted(true);
        assertTrue(completed.isCompleted());

        final Task reopened = completed.withCompleted(false);
        assertFalse(reopened.isCompleted());

        assertFalse(original.isCompleted());
        assertEquals(original.getId(), reopened.getId());
    }

    @Test
    void rejectInvalidTask() {
        assertThrows(IllegalArgumentException.class,
                () -> new Task("1", ""));

        assertThrows(IllegalArgumentException.class,
                () -> new Task("", "Study Java"));

        assertThrows(IllegalArgumentException.class,
                () -> new Task("1", "   "));
    }

    @Test
    void importedDeadlineKeepsMetadata() {
        final URI source = URI.create(
                "https://q.utoronto.ca/courses/123/assignments/456");

        final Instant due = Instant.parse("2026-12-04T22:00:00Z");

        final Task task = new Task(
                "task-123",
                "Submit assignment",
                false,
                null,
                due,
                source,
                "canvas-assignment-456",
                "deadline-456"
        );

        assertEquals(due, task.getDueAt());
        assertEquals(source, task.getSourceUrl());
        assertEquals("deadline-456", task.getDeadlineId());
        assertEquals("canvas-assignment-456",
                task.getImportKey());
    }

    @Test
    void rejectTwoDeadlineRepresentations() {
        assertThrows(IllegalArgumentException.class,
                () -> new Task(
                        "1", "Test", false,
                        LocalDate.of(2026, 12, 4),
                        Instant.parse("2026-12-04T22:00:00Z"),
                        null, null, null
                ));
    }

    @Test
    void rejectsInvalidImportMetadata() {
        assertThrows(IllegalArgumentException.class,
                () -> new Task("1", "Test", false,
                        null, null, null, " ", null, null));

        assertThrows(IllegalArgumentException.class,
                () -> new Task("1", "Test", false,
                        null, null, null, null, " ", null));

        assertThrows(IllegalArgumentException.class,
                () -> new Task("1", "Test", false,
                        null, null, null, null, null, " "));

        assertThrows(IllegalArgumentException.class,
                () -> new Task("1", "Test", false,
                        null, null, URI.create("http://example.com"),
                        null, null, null));
    }
}
