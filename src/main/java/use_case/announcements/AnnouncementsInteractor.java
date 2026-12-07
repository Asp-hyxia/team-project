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

    /**
     * Creates the interactor with an injected clock.
     *
     * @param gateway loads the announcements from Canvas
     * @param catalog stores the loaded announcements for later analysis
     * @param textExtractor converts announcement HTML into plain text
     * @param presenter receives the loading result
     * @param clock supplies the current date for the trailing-year window
     */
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
        }
        else {
            load(input);
        }
    }

    private void load(AnnouncementsInputData input) {
        presenter.presentLoading();
        final LocalDate end = LocalDate.now(clock);
        final LocalDate start = end.minusDays(WINDOW_DAYS);
        try {
            final List<Announcement> announcements = gateway.listAnnouncements(input.courseId, start, end);
            if (announcements == null) {
                presenter.presentFailure(AnnouncementsException.Code.INVALID_RESPONSE);
            }
            else {
                catalog.replaceAll(announcements);
                presenter.present(new AnnouncementsOutputData(announcements.stream()
                        .map(this::summary)
                        .collect(Collectors.toList())));
            }
        }
        catch (AnnouncementsException exception) {
            presenter.presentFailure(exception.getCode());
        }
    }

    private AnnouncementsOutputData.AnnouncementSummary summary(Announcement announcement) {
        return new AnnouncementsOutputData.AnnouncementSummary(
                announcement.getTitle(),
                announcement.getSourceUrl().toString(),
                announcement.getTime(),
                textExtractor.plainText(announcement.getContent()));
    }
}
