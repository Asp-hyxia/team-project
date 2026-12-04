package interface_adapter.announcements;

import entity.Announcement;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import use_case.summarize_announcements.AnnouncementGateway;
import use_case.summarize_announcements.SummarizeAnnouncementsException;

/** Loads one course's recent announcements off the Swing event thread. */
public final class AnnouncementsController {
    public static final class State {
        public final List<Announcement> announcements;
        public final String message;
        public final boolean loading;

        State(List<Announcement> announcements, String message, boolean loading) {
            this.announcements = List.copyOf(announcements);
            this.message = message;
            this.loading = loading;
        }
    }

    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
    private final AnnouncementGateway gateway;
    private final Executor worker;
    private final Executor ui;
    private final Consumer<State> publish;

    public AnnouncementsController(AnnouncementGateway gateway, Executor worker,
            Executor ui, Consumer<State> publish) {
        this.gateway = gateway;
        this.worker = worker;
        this.ui = ui;
        this.publish = publish;
    }

    public void load(long courseId) {
        if (courseId <= 0) {
            publish.accept(new State(List.of(), "Select a course to load announcements.", false));
            return;
        }
        publish.accept(new State(List.of(), "Loading announcements…", true));
        LocalDate end = LocalDate.now(ZONE);
        LocalDate start = end.minusDays(365);
        try {
            worker.execute(() -> {
                try {
                    List<Announcement> result = gateway.listAnnouncements(courseId, start, end);
                    if (result == null) { throw new IllegalStateException("Canvas returned no result."); }
                    List<Announcement> ordered = new ArrayList<>(result);
                    ordered.sort(Comparator.comparing(Announcement::getTime).reversed());
                    ui.execute(() -> publish.accept(new State(ordered,
                            ordered.isEmpty() ? "No announcements in the last year."
                                    : ordered.size() + " announcement(s), newest first.", false)));
                } catch (SummarizeAnnouncementsException | RuntimeException exception) {
                    ui.execute(() -> publish.accept(new State(List.of(), failureMessage(exception), false)));
                }
            });
        } catch (RejectedExecutionException exception) {
            publish.accept(new State(List.of(), "Announcement loading is unavailable. Try again.", false));
        }
    }

    private static String failureMessage(Exception exception) {
        if (exception instanceof SummarizeAnnouncementsException) {
            SummarizeAnnouncementsException.Code code = ((SummarizeAnnouncementsException) exception).getCode();
            if (code == SummarizeAnnouncementsException.Code.PERMISSION_DENIED) {
                return "Canvas denied access. Check your course access and token.";
            }
        }
        return "Could not load announcements from Canvas. Try again.";
    }
}
