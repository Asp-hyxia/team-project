package use_case.summarize_announcements;

import entity.Announcement;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import org.jsoup.Jsoup;
import use_case.academic_analysis.AcademicAnalysisException;
import use_case.academic_analysis.AnnouncementAnalysis;

/** Analyzes one selected announcement and presents only source-supported candidates. */
public final class SummarizeAnnouncementsInteractor implements SummarizeAnnouncementsInputBoundary {
    private final AnnouncementAnalysis analysis;
    private final SummarizeAnnouncementsOutputBoundary presenter;
    private final ZoneId zone;
    private final Clock clock;

    public SummarizeAnnouncementsInteractor(AnnouncementAnalysis analysis,
            SummarizeAnnouncementsOutputBoundary presenter, ZoneId zone) {
        this(analysis, presenter, zone, Clock.system(zone));
    }

    /** Clock injection keeps retrieval timestamps deterministic in tests. */
    public SummarizeAnnouncementsInteractor(AnnouncementAnalysis analysis,
            SummarizeAnnouncementsOutputBoundary presenter, ZoneId zone, Clock clock) {
        this.analysis = Objects.requireNonNull(analysis);
        this.presenter = Objects.requireNonNull(presenter);
        this.zone = Objects.requireNonNull(zone);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public void execute(SummarizeAnnouncementsInputData input) {
        if (input == null || input.announcement == null) {
            presenter.presentFailure(SummarizeAnnouncementsException.Code.INVALID_INPUT);
            return;
        }

        Announcement announcement = input.announcement;
        AnnouncementAnalysis.Result result;
        try {
            result = analysis.analyze(announcement, zone);
        } catch (AcademicAnalysisException exception) {
            presenter.presentFailure(exception.getCode() == AcademicAnalysisException.Code.MODEL_UNAVAILABLE
                    ? SummarizeAnnouncementsException.Code.SUMMARIZER_UNAVAILABLE
                    : SummarizeAnnouncementsException.Code.INVALID_RESPONSE);
            return;
        }

        if (result == null || result.summary == null || result.summary.isBlank()) {
            presenter.presentFailure(SummarizeAnnouncementsException.Code.INVALID_RESPONSE);
            return;
        }

        String sourceText = Jsoup.parseBodyFragment(announcement.getContent()).text()
                .toLowerCase(Locale.ROOT);
        List<AnnouncementAnalysis.Candidate> suggestions = supported(result.suggestedTasks, sourceText);
        List<AnnouncementAnalysis.Candidate> deadlines = supported(result.deadlineCandidates, sourceText);
        AnnouncementAnalysis.Result verified = new AnnouncementAnalysis.Result(
                result.summary.strip(), suggestions, deadlines);
        presenter.present(new SummarizeAnnouncementsOutputData(announcement, verified, clock.instant()));
    }

    private static List<AnnouncementAnalysis.Candidate> supported(
            List<AnnouncementAnalysis.Candidate> candidates, String sourceText) {
        return candidates.stream()
                .filter(candidate -> candidate != null
                        && candidate.title != null && !candidate.title.isBlank()
                        && candidate.evidence != null && !candidate.evidence.isBlank()
                        && sourceText.contains(candidate.evidence.strip().toLowerCase(Locale.ROOT)))
                .collect(Collectors.toUnmodifiableList());
    }
}
