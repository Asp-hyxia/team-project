
package data_access;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import entity.Task;
import use_case.manage_task.TaskRepository;
import use_case.manage_task.TaskStorageException;

/**
 * JSON-backed storage for UC1 tasks.
 * Loads the current file for each operation.
 */
public final class JsonTaskRepository
        implements TaskRepository {

    private static final ObjectMapper JSON =
            new ObjectMapper()
                    .enable(JsonParser.Feature
                            .STRICT_DUPLICATE_DETECTION)
                    .enable(DeserializationFeature
                            .FAIL_ON_TRAILING_TOKENS);

    private static final Object STORAGE_LOCK = new Object();

    private final Path file;

    public JsonTaskRepository() {
        this(Path.of(
                System.getProperty("user.home"),
                ".canvas-academic-assistant",
                "tasks.json"));
    }

    // Tests can use a temporary file.
    public JsonTaskRepository(Path file) {
        this.file = Objects.requireNonNull(file)
                .toAbsolutePath().normalize();
    }

    @Override
    public void save(Task task) throws TaskStorageException {
        Objects.requireNonNull(task);

        synchronized (STORAGE_LOCK) {
            final Map<String, Task> tasks = load();
            tasks.put(task.getId(), task);
            persist(tasks.values());
        }
    }

    @Override
    public Optional<Task> findById(String id)
            throws TaskStorageException {

        synchronized (STORAGE_LOCK) {
            return Optional.ofNullable(load().get(id));
        }
    }

    @Override
    public List<Task> findAll()
            throws TaskStorageException {

        synchronized (STORAGE_LOCK) {
            return List.copyOf(load().values());
        }
    }

    @Override
    public Optional<Task> findByImportKey(String key)
            throws TaskStorageException {

        if (key == null) {
            return Optional.empty();
        }

        synchronized (STORAGE_LOCK) {
            return load().values().stream()
                    .filter(t -> key.equals(t.getImportKey()))
                    .findFirst();
        }
    }

    @Override
    public Optional<Task> findByDeadlineId(String id)
            throws TaskStorageException {

        if (id == null) {
            return Optional.empty();
        }

        synchronized (STORAGE_LOCK) {
            return load().values().stream()
                    .filter(t -> id.equals(t.getDeadlineId()))
                    .findFirst();
        }
    }

    @Override
    public boolean deleteById(String id)
            throws TaskStorageException {

        synchronized (STORAGE_LOCK) {
            final Map<String, Task> tasks = load();

            if (tasks.remove(id) == null) {
                return false;
            }

            persist(tasks.values());
            return true;
        }
    }

    /**
     * Read saved tasks from JSON.
     * A missing file represents an empty task list.
     */
    private Map<String, Task> load()
            throws TaskStorageException {

        final Map<String, Task> tasks = new LinkedHashMap<>();

        if (Files.notExists(file)) {
            return tasks;
        }

        try {
            final String content = Files.readString(
                    file, StandardCharsets.UTF_8);

            final StoredTask[] saved = JSON.readValue(
                    content, StoredTask[].class);

            if (saved == null) {
                throw new IOException(
                        "Expected a JSON task array.");
            }

            for (StoredTask item : saved) {
                if (item == null || item.completed == null) {
                    throw new IOException(
                            "Invalid stored task.");
                }

                final Task task = new Task(
                        item.id,
                        item.title,
                        item.completed,
                        item.dueDate == null ? null
                                : LocalDate.parse(item.dueDate),
                        item.dueAt == null ? null
                                : Instant.parse(item.dueAt),
                        item.sourceUrl == null ? null
                                : URI.create(item.sourceUrl),
                        item.importKey,
                        item.deadlineId,
                        item.courseCode);

                if (tasks.putIfAbsent(
                        task.getId(), task) != null) {
                    throw new IOException(
                            "Duplicate stored task ID.");
                }
            }

            return tasks;
        }
        catch (IOException | RuntimeException exception) {
            throw new TaskStorageException(
                    "Cannot read saved tasks.", exception);
        }
    }

    /**
     * Write through a temporary file so an interrupted
     * write is less likely to damage the existing data.
     */
    private void persist(Collection<Task> tasks)
            throws TaskStorageException {

        Path temporary = null;

        try {
            Files.createDirectories(file.getParent());

            final List<StoredTask> saved = new ArrayList<>();

            for (Task task : tasks) {
                saved.add(StoredTask.from(task));
            }

            final byte[] content = JSON
                    .writerWithDefaultPrettyPrinter()
                    .writeValueAsBytes(saved);

            temporary = Files.createTempFile(
                    file.getParent(), "tasks-", ".tmp");

            Files.write(temporary, content);

            try {
                Files.move(
                        temporary,
                        file,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            }
            catch (AtomicMoveNotSupportedException e) {
                Files.move(
                        temporary,
                        file,
                        StandardCopyOption.REPLACE_EXISTING);
            }
        }
        catch (IOException exception) {
            throw new TaskStorageException(
                    "Cannot save tasks.", exception);
        }
        finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                }
                catch (IOException ignored) {
                    // Preserve the original error, if any.
                }
            }
        }
    }

    /**
     * JSON-specific data representation.
     * The Task Entity stays independent of Jackson.
     */
    public static final class StoredTask {
        public String id;
        public String title;
        public Boolean completed;
        public String dueDate;
        public String dueAt;
        public String sourceUrl;
        public String importKey;
        public String deadlineId;
        public String courseCode;

        public StoredTask() {
        }

        public static StoredTask from(Task task) {
            final StoredTask item = new StoredTask();

            item.id = task.getId();
            item.title = task.getTitle();
            item.completed = task.isCompleted();

            item.dueDate = task.getDueDate() == null
                    ? null : task.getDueDate().toString();

            item.dueAt = task.getDueAt() == null
                    ? null : task.getDueAt().toString();

            item.sourceUrl = task.getSourceUrl() == null
                    ? null : task.getSourceUrl().toString();

            item.importKey = task.getImportKey();
            item.deadlineId = task.getDeadlineId();
            item.courseCode = task.getCourseCode();

            return item;
        }
    }
}
