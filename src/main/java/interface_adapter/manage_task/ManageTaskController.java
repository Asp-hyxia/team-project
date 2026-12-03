package interface_adapter.manage_task;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import use_case.manage_task.ManageTaskInputBoundary;
import use_case.manage_task.ManageTaskInputData;
import use_case.manage_task.ManageTaskOutputBoundary;

/** Serializes task commands on the supplied worker (never blocks Swing). */
public final class ManageTaskController {
    private final ManageTaskInputBoundary interactor;
    private final ManageTaskOutputBoundary output;
    private final Executor worker;
    private final Queue<ManageTaskInputData> pending = new ArrayDeque<>();
    private boolean draining;

    public ManageTaskController(ManageTaskInputBoundary interactor,
                                Executor worker,
                                ManageTaskOutputBoundary output) {
        this.interactor = interactor;
        this.worker = worker;
        this.output = output;
    }

    public void create(String title, String dueDateText) {
        LocalDate dueDate;
        try {
            dueDate = dueDateText == null || dueDateText.isBlank()
                    ? null : LocalDate.parse(dueDateText.strip());
        }
        catch (DateTimeParseException exception) {
            output.presentFailure(ManageTaskOutputBoundary.Failure.INVALID_INPUT);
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
            output.presentFailure(ManageTaskOutputBoundary.Failure.STORAGE_ERROR);
        }
    }

    private void drain() {
        while (true) {
            ManageTaskInputData next;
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
                output.presentFailure(ManageTaskOutputBoundary.Failure.STORAGE_ERROR);
            }
        }
    }
}
