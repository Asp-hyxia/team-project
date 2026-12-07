package interface_adapter.announcements;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import use_case.announcements.AnnouncementsException;
import use_case.announcements.AnnouncementsOutputBoundary;
import use_case.announcements.AnnouncementsOutputData;

/** Maps the announcement-listing output to display-ready rows. */
public final class AnnouncementsPresenter implements AnnouncementsOutputBoundary {
    private static final DateTimeFormatter POSTED = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AnnouncementsViewModel model;
    private final ZoneId zone;

    public AnnouncementsPresenter(AnnouncementsViewModel model, ZoneId zone) {
        this.model = Objects.requireNonNull(model);
        this.zone = Objects.requireNonNull(zone);
    }

    @Override
    public void presentLoading() {
        model.setState(new AnnouncementsViewModel.State(List.of(), "Loading announcements…"));
    }

    @Override
    public void present(AnnouncementsOutputData output) {
        final List<AnnouncementsViewModel.Row> rows = output.announcements.stream()
                .sorted(Comparator.comparing(
                        (AnnouncementsOutputData.AnnouncementSummary summary) -> summary.postedAt).reversed())
                .map(summary -> {
                    return new AnnouncementsViewModel.Row(
                            summary.url,
                            summary.title,
                            POSTED.format(summary.postedAt.atZone(zone)),
                            summary.plainText);
                })
                .collect(Collectors.toList());
        final String message = rows.isEmpty()
                ? "No announcements in the last year."
                : rows.size() + " announcement(s), newest first.";
        model.setState(new AnnouncementsViewModel.State(rows, message));
    }

    @Override
    public void presentFailure(AnnouncementsException.Code code) {
        model.setState(new AnnouncementsViewModel.State(List.of(), messageFor(code)));
    }

    private static String messageFor(AnnouncementsException.Code code) {
        switch (code) {
            case INVALID_INPUT:
                return "Select a course to load announcements.";
            case PERMISSION_DENIED:
                return "Canvas denied access. Check your course access and token.";
            case SERVICE_BUSY:
                return "Announcement loading is unavailable. Try again.";
            case INVALID_RESPONSE:
                return "Canvas returned an unexpected response. Try again.";
            case ANNOUNCEMENTS_UNAVAILABLE:
                return "Could not load announcements from Canvas. Try again.";
            case UNEXPECTED_FAILURE:
                return "Could not load announcements from Canvas. Try again.";
            default:
                return "Could not load announcements from Canvas. Try again.";
        }
    }
}
