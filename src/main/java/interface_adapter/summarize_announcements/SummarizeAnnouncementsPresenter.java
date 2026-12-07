package interface_adapter.summarize_announcements;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import use_case.summarize_announcements.SummarizeAnnouncementsException;
import use_case.summarize_announcements.SummarizeAnnouncementsOutputBoundary;
import use_case.summarize_announcements.SummarizeAnnouncementsOutputData;

/** Maps use case output to display strings; no Swing, no network, no business rules. */
public final class SummarizeAnnouncementsPresenter implements SummarizeAnnouncementsOutputBoundary {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter RETRIEVED = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm z");

    private final SummarizeAnnouncementsViewModel model;
    private final ZoneId zone;

    public SummarizeAnnouncementsPresenter(SummarizeAnnouncementsViewModel model) {
        this(model, ZoneId.systemDefault());
    }

    /** Zone injection keeps date formatting deterministic in tests. */
    SummarizeAnnouncementsPresenter(SummarizeAnnouncementsViewModel model, ZoneId zone) {
        this.model = Objects.requireNonNull(model);
        this.zone = Objects.requireNonNull(zone);
    }

    @Override
    public void present(SummarizeAnnouncementsOutputData output) {
        final List<SummarizeAnnouncementsViewModel.Row> rows = List.of(new SummarizeAnnouncementsViewModel.Row(
                output.getAnnouncementTitle(),
                DATE.format(output.getPostedAt().atZone(zone).toLocalDate()),
                output.getAnnouncementUrl()));
        final List<SummarizeAnnouncementsViewModel.DeadlineCandidate> candidates = output.getCandidates().stream()
                .map(candidate -> {
                    return new SummarizeAnnouncementsViewModel.DeadlineCandidate(
                            candidate.getTitle(),
                            candidate.getDue(),
                            candidate.getEvidence(),
                            candidate.getDueDate(),
                            candidate.getDueAt(),
                            output.getAnnouncementUrl());
                })
                .collect(Collectors.toList());
        model.setState(new SummarizeAnnouncementsViewModel.State(rows, output.getSummary(),
                "Announcement analyzed.", "Analyzed " + RETRIEVED.format(output.getRetrievedAt().atZone(zone)),
                candidates));
    }

    @Override
    public void presentFailure(SummarizeAnnouncementsException.Code code) {
        final String message;
        switch (code) {
            case INVALID_INPUT:
                message = "Select an announcement to summarize.";
                break;
            case ANNOUNCEMENT_NOT_LOADED:
                message = "That announcement is no longer loaded. Reload the course.";
                break;
            case PERMISSION_DENIED:
                message = "Canvas denied access to these announcements. Check your current course access.";
                break;
            case ANNOUNCEMENTS_UNAVAILABLE:
                message = "The announcements could not be retrieved. Please try again.";
                break;
            case SUMMARIZER_UNAVAILABLE:
                message = "The summary could not be generated. Please try again.";
                break;
            case SERVICE_BUSY:
                message = "A request is already running. Please wait for it to finish.";
                break;
            case UNEXPECTED_FAILURE:
                message = "The request failed unexpectedly. You can try again.";
                break;
            default:
                message = "The service returned an invalid response. Please try again.";
                break;
        }
        model.setState(new SummarizeAnnouncementsViewModel.State(
                List.of(), "", message, "", List.of()));
    }
}
