package interface_adapter.summarize_announcements;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import use_case.summarize_announcements.SummarizeAnnouncementsException;

final class SummarizeAnnouncementsControllerTest {
    @Test
    void failedAnnouncementDoesNotStopTheBatchAndCompletionRunsOnce() {
        final List<String> requested = new ArrayList<>();
        final List<SummarizeAnnouncementsException.Code> failures = new ArrayList<>();
        final AtomicInteger completions = new AtomicInteger();
        final SummarizeAnnouncementsController controller = new SummarizeAnnouncementsController(input -> {
            requested.add(input.getAnnouncementUrl());
            if ("broken".equals(input.getAnnouncementUrl())) {
                throw new IllegalStateException("Failed to summarize");
            }
        }, Runnable::run, failures::add);

        controller.summarizeAll(List.of("broken", "next"), completions::incrementAndGet);

        assertEquals(List.of("broken", "next"), requested);
        assertEquals(List.of(SummarizeAnnouncementsException.Code.UNEXPECTED_FAILURE), failures);
        assertEquals(1, completions.get());
    }

    @Test
    void rejectedBatchReportsBusyAndAllowsAnotherSubmission() {
        final List<String> requested = new ArrayList<>();
        final List<SummarizeAnnouncementsException.Code> failures = new ArrayList<>();
        final AtomicBoolean reject = new AtomicBoolean(true);
        final AtomicInteger completions = new AtomicInteger();
        final SummarizeAnnouncementsController controller = new SummarizeAnnouncementsController(
                input -> requested.add(input.getAnnouncementUrl()), action -> {
                    if (reject.getAndSet(false)) {
                        throw new RejectedExecutionException("Worker unavailable");
                    }
                    action.run();
                }, failures::add);

        controller.summarizeAll(List.of("rejected"), completions::incrementAndGet);

        assertTrue(requested.isEmpty());
        assertEquals(List.of(SummarizeAnnouncementsException.Code.SERVICE_BUSY), failures);
        assertEquals(1, completions.get());

        controller.summarize("retry");

        assertEquals(List.of("retry"), requested);
        assertEquals(1, failures.size());
    }

    @Test
    void secondSubmissionWhileRunningCompletesWithoutSchedulingAnotherBatch() {
        final Queue<Runnable> pending = new ArrayDeque<>();
        final List<String> requested = new ArrayList<>();
        final List<SummarizeAnnouncementsException.Code> failures = new ArrayList<>();
        final List<String> completions = new ArrayList<>();
        final SummarizeAnnouncementsController controller = new SummarizeAnnouncementsController(
                input -> requested.add(input.getAnnouncementUrl()), pending::add, failures::add);

        controller.summarizeAll(List.of("first"), () -> completions.add("first"));
        controller.summarizeAll(List.of("second"), () -> completions.add("second"));

        assertEquals(1, pending.size());
        assertEquals(List.of("second"), completions);
        assertTrue(requested.isEmpty());

        pending.remove().run();

        assertEquals(List.of("first"), requested);
        assertEquals(List.of("second", "first"), completions);
        assertTrue(failures.isEmpty());
    }
}
