package interface_adapter.manage_task;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import use_case.manage_task.ManageTaskInputBoundary;
import use_case.manage_task.ManageTaskInputData;

/** Serializes task commands on the supplied worker (never blocks Swing). */
public final class ManageTaskController {
    private final ManageTaskInputBoundary interactor;
    private final Runnable onInvalidInput;
    private final Runnable onStorageFailure;
    private final Executor worker;
    private final Queue<ManageTaskInputData> pending = new ArrayDeque<>();
    private boolean draining;

    public ManageTaskController(ManageTaskInputBoundary interactor,
                                Executor worker,
                                Runnable onInvalidInput,
                                Runnable onStorageFailure) {
        this.interactor = interactor;
        this.worker = worker;
        this.onInvalidInput = onInvalidInput;
        this.onStorageFailure = onStorageFailure;
    }

    public void create(String title, String dueDateText) {
        final LocalDate dueDate;
        try {
            dueDate = dueDateText == null || dueDateText.isBlank()
                    ? null : LocalDate.parse(dueDateText.strip());
        }
        catch (DateTimeParseException exception) {
            onInvalidInput.run();
            return;
        }
        submit(ManageTaskInputData.create(title, dueDate));
    }

    public void refresh() {
        submit(ManageTaskInputData.list());
    }

    public void complete(String id) {
        submit(ManageTaskInputData.complete(id));
    }

    public void reopen(String id) {
        submit(ManageTaskInputData.reopen(id));
    }

    public void delete(String id) {
        submit(ManageTaskInputData.delete(id));
    }

    private void submit(ManageTaskInputData input) {
        synchronized (this) {
            pending.add(input);
            if (draining) {
                return;
            }
            draining = true;
        }
        try {
            worker.execute(this::drain);
        }
        catch (RejectedExecutionException exception) {
            synchronized (this) {
                pending.clear();
                draining = false;
            }
            onStorageFailure.run();
        }
    }

    private void drain() {
        while (true) {
            final ManageTaskInputData next;
            synchronized (this) {
                next = pending.poll();
                if (next == null) {
                    draining = false;
                    return;
                }
            }
            try {
                interactor.execute(next);
            }
            catch (RuntimeException exception) {
                onStorageFailure.run();
            }
        }
    }
}
