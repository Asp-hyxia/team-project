package use_case.summarize_announcements;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.fail;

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

    @Test
    void analyzesCataloguedAnnouncementAndEmitsEntityFreeOutput() {
        final OutputCapture output = new OutputCapture();

        new SummarizeAnnouncementsInteractor(analysis(), new Catalog(List.of(ANNOUNCEMENT)), new Extractor(),
                output, ZONE, CLOCK)
                .execute(new SummarizeAnnouncementsInputData(ANNOUNCEMENT.getSourceUrl().toString()));

        assertNull(output.failure);
        assertNotNull(output.output);
        assertEquals("Project groups", output.output.getAnnouncementTitle());
        assertEquals(ANNOUNCEMENT.getSourceUrl().toString(), output.output.getAnnouncementUrl());
        assertEquals(Instant.parse("2026-11-19T15:00:00Z"), output.output.getPostedAt());
        assertEquals(CLOCK.instant(), output.output.getRetrievedAt());
        assertEquals("Summary", output.output.getSummary());

        assertEquals(2, output.output.getCandidates().size());
        final SummarizeAnnouncementsOutputData.Candidate group = output.output.getCandidates().get(0);
        assertEquals("Group deadline", group.getTitle());
        assertEquals("2026-11-25", group.getDue());
        assertEquals("by November 25", group.getEvidence());
        assertEquals(LocalDate.of(2026, 11, 25), group.getDueDate());
        assertNull(group.getDueAt());

        final SummarizeAnnouncementsOutputData.Candidate quiz = output.output.getCandidates().get(1);
        assertEquals("Quiz", quiz.getTitle());
        assertNull(quiz.getDueDate());
        assertEquals(Instant.parse("2026-11-26T20:00:00Z"), quiz.getDueAt());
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

    @Test
    void invalidModelResponseIsPresentedAsARecoverableFailure() {
        final OutputCapture output = new OutputCapture();
        final AnnouncementAnalysis invalid = (announcement, zone) -> {
            throw new AcademicAnalysisException(AcademicAnalysisException.Code.INVALID_RESPONSE);
        };

        new SummarizeAnnouncementsInteractor(invalid, new Catalog(List.of(ANNOUNCEMENT)), new Extractor(),
                output, ZONE).execute(new SummarizeAnnouncementsInputData(ANNOUNCEMENT.getSourceUrl().toString()));

        assertEquals(SummarizeAnnouncementsException.Code.INVALID_RESPONSE, output.failure);
        assertNull(output.output);
    }

    @Test
    void missingModelResultProducesNoSummary() {
        final OutputCapture output = new OutputCapture();

        new SummarizeAnnouncementsInteractor((announcement, zone) -> null, new Catalog(List.of(ANNOUNCEMENT)),
                new Extractor(), output, ZONE)
                .execute(new SummarizeAnnouncementsInputData(ANNOUNCEMENT.getSourceUrl().toString()));

        assertEquals(SummarizeAnnouncementsException.Code.INVALID_RESPONSE, output.failure);
        assertNull(output.output);
    }

    @Test
    void exceptionRetainsTheFailureCodeForCallers() {
        final SummarizeAnnouncementsException failure =
                new SummarizeAnnouncementsException(SummarizeAnnouncementsException.Code.SERVICE_BUSY);

        assertEquals(SummarizeAnnouncementsException.Code.SERVICE_BUSY, failure.getCode());
        assertEquals("SERVICE_BUSY", failure.getMessage());
    }

    private static AnnouncementAnalysis analysis() {
        return (announcement, zone) -> {
            assertSame(ANNOUNCEMENT, announcement);
            assertEquals(ZONE, zone);
            return analysisResult();
        };
    }

    private static AnnouncementAnalysis.Result analysisResult() {
        return new AnnouncementAnalysis.Result("  Summary  ",
                List.of(new AnnouncementAnalysis.Candidate("Group deadline",
                                AcademicDueDate.on(LocalDate.of(2026, 11, 25)), "by November 25"),
                        new AnnouncementAnalysis.Candidate("Quiz",
                                AcademicDueDate.at(OffsetDateTime.parse("2026-11-26T15:00:00-05:00")),
                                "November 26 at 3pm"),
                        new AnnouncementAnalysis.Candidate("Undated candidate", null,
                                "Read the project brief"),
                        new AnnouncementAnalysis.Candidate("Unsupported date", null, "by December 2")));
    }

    private static final class Catalog implements AnnouncementCatalog {
        private final List<Announcement> announcements;

        private Catalog(List<Announcement> initial) {
            this.announcements = List.copyOf(initial);
        }

        @Override
        public void replaceAll(List<Announcement> next) {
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
        public void present(SummarizeAnnouncementsOutputData presented) {
            this.output = presented;
        }

        @Override
        public void presentFailure(SummarizeAnnouncementsException.Code code) {
            this.failure = code;
        }
    }
}
