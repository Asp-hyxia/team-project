
package interface_adapter.deadline_briefing;

import use_case.deadline_briefing.DeadlineTaskImportOutputBoundary;

import java.util.function.Consumer;

public final class DeadlineTaskImportPresenter
        implements DeadlineTaskImportOutputBoundary {

    private final Consumer<String> messageHandler;
    private final Runnable refreshCalendar;
    private final Runnable refreshTodo;

    public DeadlineTaskImportPresenter(
            Consumer<String> messageHandler,
            Runnable refreshCalendar,
            Runnable refreshTodo) {

        this.messageHandler = messageHandler;
        this.refreshCalendar = refreshCalendar;
        this.refreshTodo = refreshTodo;
    }

    @Override
    public void prepareSuccessView(String taskId) {

        messageHandler.accept("Task added to To Do.");

        refreshTodo.run();
        refreshCalendar.run();
    }

    @Override
    public void prepareAlreadyExistsView(String taskId) {

        messageHandler.accept("Task already exists in To Do.");

        refreshTodo.run();
        refreshCalendar.run();
    }

    @Override
    public void prepareFailView(String errorMessage) {

        messageHandler.accept(errorMessage);
    }
}
