package use_case.summarize_announcements;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import entity.Announcement;
import use_case.academic_analysis.AcademicAnalysisException;
import use_case.academic_analysis.AcademicDueDate;
import use_case.academic_analysis.AnnouncementAnalysis;
import use_case.announcements.AnnouncementCatalog;
import use_case.announcements.AnnouncementTextExtractor;

class SummarizeAnnouncementsInteractorTest {
    private static final long COURSE = 444184;
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
    private static final Announcement ANNOUNCEMENT = new Announcement("a1", COURSE, "CSC207",
            Instant.parse("2026-11-19T15:00:00Z"), "Project groups",
            "Join your project group by November 25. Quiz opens November 26 at 3pm. Read the project brief.",
            URI.create("https://canvas.example.edu/courses/444184/announcements/1"));
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZONE);

    private static final class Catalog implements AnnouncementCatalog {
        private final List<Announcement> announcements;

        private Catalog(List<Announcement> announcements) {
            this.announcements = List.copyOf(announcements);
        }

        @Override
        public void replaceAll(List<Announcement> announcements) {
            throw new AssertionError("Analysis must not write the catalog.");
        }

        @Override
        public Optional<Announcement> findBySourceUrl(String sourceUrl) {
            return announcements.stream()
                    .filter(announcement -> announcement.getSourceUrl().toString().equals(sourceUrl))
                    .findFirst();
        }
    }

    private static final class Extractor implements AnnouncementTextExtractor {
        @Override
        public String plainText(String html) {
            return html;
        }
    }

    private static final class OutputCapture implements SummarizeAnnouncementsOutputBoundary {
        private SummarizeAnnouncementsOutputData output;
        private SummarizeAnnouncementsException.Code failure;

        @Override
                public void present(SummarizeAnnouncementsOutputData output) {
            this.output = output;
        }

        @Override
                public void presentFailure(SummarizeAnnouncementsException.Code code) {
            this.failure = code;
        }
    }

    @Test
    void analyzesCataloguedAnnouncementAndEmitsEntityFreeOutput() {
        final OutputCapture output = new OutputCapture();
        final AnnouncementAnalysis analysis = (announcement, zone) -> {
            assertSame(ANNOUNCEMENT, announcement);
            assertEquals(ZONE, zone);
            return new AnnouncementAnalysis.Result("  Summary  ",
                    List.of(new AnnouncementAnalysis.Candidate("Group deadline",
                                    AcademicDueDate.on(LocalDate.of(2026, 11, 25)), "by November 25"),
                            new AnnouncementAnalysis.Candidate("Quiz",
                                    AcademicDueDate.at(OffsetDateTime.parse("2026-11-26T15:00:00-05:00")),
                                    "November 26 at 3pm"),
                            new AnnouncementAnalysis.Candidate("Undated candidate", null,
                                    "Read the project brief"),
                            new AnnouncementAnalysis.Candidate("Unsupported date", null, "by December 2")));
        };

        new SummarizeAnnouncementsInteractor(analysis, new Catalog(List.of(ANNOUNCEMENT)), new Extractor(),
                output, ZONE, CLOCK)
                .execute(new SummarizeAnnouncementsInputData(ANNOUNCEMENT.getSourceUrl().toString()));

        assertNull(output.failure);
        assertNotNull(output.output);
        assertEquals("Project groups", output.output.announcementTitle);
        assertEquals(ANNOUNCEMENT.getSourceUrl().toString(), output.output.announcementUrl);
        assertEquals(Instant.parse("2026-11-19T15:00:00Z"), output.output.postedAt);
        assertEquals(CLOCK.instant(), output.output.retrievedAt);
        assertEquals("Summary", output.output.summary);

        assertEquals(2, output.output.candidates.size());
        final SummarizeAnnouncementsOutputData.Candidate group = output.output.candidates.get(0);
        assertEquals("Group deadline", group.title);
        assertEquals("2026-11-25", group.due);
        assertEquals("by November 25", group.evidence);
        assertEquals(LocalDate.of(2026, 11, 25), group.dueDate);
        assertNull(group.dueAt);

        final SummarizeAnnouncementsOutputData.Candidate quiz = output.output.candidates.get(1);
        assertEquals("Quiz", quiz.title);
        assertNull(quiz.dueDate);
        assertEquals(Instant.parse("2026-11-26T20:00:00Z"), quiz.dueAt);
    }

    @Test
    void blankUrlFailsBeforeTouchingTheCatalogOrModel() {
        final OutputCapture output = new OutputCapture();
        final AnnouncementAnalysis unused = (announcement, zone) -> fail("Analysis must not run without a URL.");

        new SummarizeAnnouncementsInteractor(unused, new Catalog(List.of()), new Extractor(), output, ZONE, CLOCK)
                .execute(new SummarizeAnnouncementsInputData(" "));

        assertEquals(SummarizeAnnouncementsException.Code.INVALID_INPUT, output.failure);
        assertNull(output.output);
    }

    @Test
    void announcementMissingFromTheCatalogIsReported() {
        final OutputCapture output = new OutputCapture();
        final AnnouncementAnalysis unused =
                (announcement, zone) -> fail("Analysis must not run without an announcement.");

        new SummarizeAnnouncementsInteractor(unused, new Catalog(List.of()), new Extractor(), output, ZONE, CLOCK)
                .execute(new SummarizeAnnouncementsInputData(ANNOUNCEMENT.getSourceUrl().toString()));

        assertEquals(SummarizeAnnouncementsException.Code.ANNOUNCEMENT_NOT_LOADED, output.failure);
        assertNull(output.output);
    }

    @Test
    void modelFailureIsMappedToSummarizerUnavailable() {
        final OutputCapture output = new OutputCapture();
        final AnnouncementAnalysis unavailable = (announcement, zone) -> {
            throw new AcademicAnalysisException(AcademicAnalysisException.Code.MODEL_UNAVAILABLE);
        };

        new SummarizeAnnouncementsInteractor(unavailable, new Catalog(List.of(ANNOUNCEMENT)), new Extractor(),
                output, ZONE, CLOCK)
                .execute(new SummarizeAnnouncementsInputData(ANNOUNCEMENT.getSourceUrl().toString()));

        assertEquals(SummarizeAnnouncementsException.Code.SUMMARIZER_UNAVAILABLE, output.failure);
    }
}
