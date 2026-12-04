package interface_adapter.summarize_announcements;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import entity.Announcement;
import use_case.academic_analysis.AnnouncementAnalysis;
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
        this.model = model;
        this.zone = zone;
    }

    @Override
    public void present(SummarizeAnnouncementsOutputData output) {
        Announcement announcement = output.announcement;
        List<SummarizeAnnouncementsViewModel.Row> rows = List.of(new SummarizeAnnouncementsViewModel.Row(
                announcement.getTitle(), DATE.format(announcement.getTime().atZone(zone).toLocalDate()),
                announcement.getSourceUrl().toString()));
        List<SummarizeAnnouncementsViewModel.Suggestion> tasks = output.analysis.suggestedTasks.stream()
                .map(candidate -> toSuggestion(candidate, false)).collect(Collectors.toList());
        List<SummarizeAnnouncementsViewModel.Suggestion> deadlines = output.analysis.deadlineCandidates.stream()
                .map(candidate -> toSuggestion(candidate, true)).collect(Collectors.toList());
        model.setState(new SummarizeAnnouncementsViewModel.State(rows, output.analysis.summary,
                "Announcement analyzed.", "Analyzed " + RETRIEVED.format(output.retrievedAt.atZone(zone)),
                false, tasks, deadlines));
    }

    private SummarizeAnnouncementsViewModel.Suggestion toSuggestion(
            AnnouncementAnalysis.Candidate candidate, boolean showDue) {
        String due = showDue && candidate.due != null ? candidate.due.toString()
                : candidate.due == null ? "" : DATE.format(candidate.due.dateIn(zone));
        return new SummarizeAnnouncementsViewModel.Suggestion(candidate.title, due, candidate.evidence);
    }

    @Override
    public void presentFailure(SummarizeAnnouncementsException.Code code) {
        String message;
        switch (code) {
            case INVALID_INPUT:
                message = "Select an announcement to summarize.";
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
                List.of(), "", message, "", false, List.of(), List.of()));
    }
}
