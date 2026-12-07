package use_case.announcements;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import entity.Announcement;

/** Loads one course's announcements for the trailing year and caches them for analysis. */
public final class AnnouncementsInteractor implements AnnouncementsInputBoundary {
    private static final int WINDOW_DAYS = 365;

    private final AnnouncementGateway gateway;
    private final AnnouncementCatalog catalog;
    private final AnnouncementTextExtractor textExtractor;
    private final AnnouncementsOutputBoundary presenter;
    private final Clock clock;

    public AnnouncementsInteractor(AnnouncementGateway gateway, AnnouncementCatalog catalog,
            AnnouncementTextExtractor textExtractor, AnnouncementsOutputBoundary presenter, ZoneId zone) {
        this(gateway, catalog, textExtractor, presenter, Clock.system(Objects.requireNonNull(zone)));
    }

    /** Clock injection keeps the trailing-year window deterministic in tests. */
    public AnnouncementsInteractor(AnnouncementGateway gateway, AnnouncementCatalog catalog,
            AnnouncementTextExtractor textExtractor, AnnouncementsOutputBoundary presenter, Clock clock) {
        this.gateway = Objects.requireNonNull(gateway);
        this.catalog = Objects.requireNonNull(catalog);
        this.textExtractor = Objects.requireNonNull(textExtractor);
        this.presenter = Objects.requireNonNull(presenter);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public void execute(AnnouncementsInputData input) {
        if (input == null || input.courseId <= 0) {
            presenter.presentFailure(AnnouncementsException.Code.INVALID_INPUT);
            return;
        }

        presenter.presentLoading();
        final LocalDate end = LocalDate.now(clock);
        final LocalDate start = end.minusDays(WINDOW_DAYS);
        try {
            final List<Announcement> announcements = gateway.listAnnouncements(input.courseId, start, end);
            if (announcements == null) {
                presenter.presentFailure(AnnouncementsException.Code.INVALID_RESPONSE);
                return;
            }
            catalog.replaceAll(announcements);
            presenter.present(new AnnouncementsOutputData(announcements.stream()
                    .map(announcement -> {
                        return new AnnouncementsOutputData.AnnouncementSummary(
                                announcement.getTitle(),
                                announcement.getSourceUrl().toString(),
                                announcement.getTime(),
                                textExtractor.plainText(announcement.getContent()));
                    })
                    .collect(Collectors.toList())));
        }
        catch (AnnouncementsException exception) {
            presenter.presentFailure(exception.getCode());
        }
        catch (RuntimeException exception) {
            presenter.presentFailure(AnnouncementsException.Code.UNEXPECTED_FAILURE);
        }
    }
}
