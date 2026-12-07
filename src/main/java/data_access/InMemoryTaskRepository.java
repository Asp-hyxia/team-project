
package data_access;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import entity.Task;
import use_case.manage_task.TaskRepository;

public class InMemoryTaskRepository
        implements TaskRepository {

    private final Map<String, Task> tasks =
            new LinkedHashMap<>();

    @Override
    public void save(Task task) {
        Objects.requireNonNull(task);
        tasks.put(task.getId(), task);
    }

    @Override
    public Optional<Task> findById(String id) {
        return Optional.ofNullable(tasks.get(id));
    }

    @Override
    public List<Task> findAll() {
        return new ArrayList<>(tasks.values());
    }

    @Override
    public Optional<Task> findByImportKey(String importKey) {
        if (importKey == null) {
            return Optional.empty();
        }

        return tasks.values().stream()
                .filter(task -> importKey.equals(
                        task.getImportKey()))
                .findFirst();
    }

    @Override
    public Optional<Task> findByDeadlineId(
            String deadlineId) {
        if (deadlineId == null) {
            return Optional.empty();
        }

        return tasks.values().stream()
                .filter(task -> deadlineId.equals(
                        task.getDeadlineId()))
                .findFirst();
    }

    @Override
    public boolean deleteById(String id) {
        return tasks.remove(id) != null;
    }
}
