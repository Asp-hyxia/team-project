package interface_adapter;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.RejectedExecutionException;

import org.junit.jupiter.api.Test;

import interface_adapter.ask_page.*;

class AskPageControllerTest {
    @Test void rejectedTaskIsReportedAndCanBeRetried() {
        final AskPageViewModel model = new AskPageViewModel();
        final AskPagePresenter presenter = new AskPagePresenter(model);
        final AskPageController controller = new AskPageController(input -> fail("Never scheduled"),
                task -> { throw new RejectedExecutionException(); }, presenter::presentFailure);
        controller.ask(1, "page", "Question");
        assertTrue(model.getState().message.contains("could not start"));
        controller.ask(1, "page", "Retry");
        assertTrue(model.getState().message.contains("could not start"));
    }

    @Test void unexpectedFailureIsReportedAndNextRequestCanRun() {
        final AskPageViewModel model = new AskPageViewModel();
        final AskPagePresenter presenter = new AskPagePresenter(model);
        final java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        final AskPageController controller = new AskPageController(input -> {
            calls.incrementAndGet(); throw new IllegalStateException("private details");
        }, Runnable::run, presenter::presentFailure);
        controller.ask(1, "page", "Question");
        assertTrue(model.getState().message.contains("unexpectedly"));
        assertFalse(model.getState().message.contains("private"));
        controller.ask(1, "page", "Retry");
        assertEquals(2, calls.get());
    }
}
