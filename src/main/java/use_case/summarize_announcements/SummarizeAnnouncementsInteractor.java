package use_case.summarize_announcements;

import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

import entity.Announcement;
import use_case.academic_analysis.AcademicAnalysisException;
import use_case.academic_analysis.AnnouncementAnalysis;
import use_case.announcements.AnnouncementCatalog;
import use_case.announcements.AnnouncementTextExtractor;

/** Analyzes the selected announcement and presents only source-supported candidates. */
public final class SummarizeAnnouncementsInteractor implements SummarizeAnnouncementsInputBoundary {
    private final AnnouncementAnalysis analysis;
    private final AnnouncementCatalog catalog;
    private final AnnouncementTextExtractor textExtractor;
    private final SummarizeAnnouncementsOutputBoundary presenter;
    private final ZoneId zone;
    private final Clock clock;

    public SummarizeAnnouncementsInteractor(AnnouncementAnalysis analysis, AnnouncementCatalog catalog,
            AnnouncementTextExtractor textExtractor, SummarizeAnnouncementsOutputBoundary presenter, ZoneId zone) {
        this(analysis, catalog, textExtractor, presenter, zone, Clock.system(Objects.requireNonNull(zone)));
    }

    /** Clock injection keeps the retrieval timestamp deterministic in tests. */
    public SummarizeAnnouncementsInteractor(AnnouncementAnalysis analysis, AnnouncementCatalog catalog,
            AnnouncementTextExtractor textExtractor, SummarizeAnnouncementsOutputBoundary presenter, ZoneId zone,
            Clock clock) {
        this.analysis = Objects.requireNonNull(analysis);
        this.catalog = Objects.requireNonNull(catalog);
        this.textExtractor = Objects.requireNonNull(textExtractor);
        this.presenter = Objects.requireNonNull(presenter);
        this.zone = Objects.requireNonNull(zone);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public void execute(SummarizeAnnouncementsInputData input) {
        if (input == null || input.getAnnouncementUrl() == null || input.getAnnouncementUrl().isBlank()) {
            presenter.presentFailure(SummarizeAnnouncementsException.Code.INVALID_INPUT);
            return;
        }

        final Announcement announcement = catalog.findBySourceUrl(input.getAnnouncementUrl()).orElse(null);
        if (announcement == null) {
            presenter.presentFailure(SummarizeAnnouncementsException.Code.ANNOUNCEMENT_NOT_LOADED);
            return;
        }

        final AnnouncementAnalysis.Result result;
        try {
            result = analysis.analyze(announcement, zone);
        }
        catch (AcademicAnalysisException exception) {
            presenter.presentFailure(exception.getCode() == AcademicAnalysisException.Code.MODEL_UNAVAILABLE
                    ? SummarizeAnnouncementsException.Code.SUMMARIZER_UNAVAILABLE
                    : SummarizeAnnouncementsException.Code.INVALID_RESPONSE);
            return;
        }

        if (result == null || result.summary == null || result.summary.isBlank()) {
            presenter.presentFailure(SummarizeAnnouncementsException.Code.INVALID_RESPONSE);
            return;
        }

        final String sourceText = textExtractor.plainText(announcement.getContent()).toLowerCase(Locale.ROOT);
        final List<SummarizeAnnouncementsOutputData.Candidate> candidates =
                supportedWithExplicitDueDate(result.deadlineCandidates, sourceText);
        presenter.present(new SummarizeAnnouncementsOutputData(
                announcement.getTitle(),
                announcement.getSourceUrl().toString(),
                announcement.getTime(),
                clock.instant(),
                result.summary.strip(),
                candidates));
    }

    /** A task is a To-Do only when it has a parsed due date and matching source wording. */
    private static List<SummarizeAnnouncementsOutputData.Candidate> supportedWithExplicitDueDate(
            List<AnnouncementAnalysis.Candidate> candidates, String sourceText) {
        return candidates.stream()
                .filter(candidate -> {
                    return candidate != null
                        && candidate.title != null && !candidate.title.isBlank()
                        && candidate.due != null
                        && candidate.evidence != null && !candidate.evidence.isBlank()
                        && sourceText.contains(candidate.evidence.strip().toLowerCase(Locale.ROOT));
                })
                .map(candidate -> {
                    return new SummarizeAnnouncementsOutputData.Candidate(
                            candidate.title,
                            candidate.due.toString(),
                            candidate.evidence,
                            candidate.due.dateTime == null ? candidate.due.date : null,
                            candidate.due.dateTime == null ? null : candidate.due.dateTime.toInstant());
                })
                .collect(Collectors.toList());
    }
}
