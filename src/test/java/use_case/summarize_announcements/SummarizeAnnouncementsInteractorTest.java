package use_case.summarize_announcements;

import entity.Announcement;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import use_case.academic_analysis.AcademicAnalysisException;
import use_case.academic_analysis.AcademicDueDate;
import use_case.academic_analysis.AnnouncementAnalysis;

import static org.junit.jupiter.api.Assertions.*;

class SummarizeAnnouncementsInteractorTest {
    private static final long COURSE = 444184;
    private static final Announcement ANNOUNCEMENT = new Announcement("a1", COURSE, "CSC207",
            Instant.parse("2026-11-19T15:00:00Z"), "Project groups",
            "Join your project group by November 25. Read the project brief.",
            URI.create("https://canvas.example.edu/courses/444184/announcements/1"));
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZoneOffset.UTC);

    private static final class OutputCapture implements SummarizeAnnouncementsOutputBoundary {
        private SummarizeAnnouncementsOutputData output;
        private SummarizeAnnouncementsException.Code failure;

        @Override
        public void present(SummarizeAnnouncementsOutputData output) { this.output = output; }

        @Override
        public void presentFailure(SummarizeAnnouncementsException.Code code) { this.failure = code; }
    }

    @Test
    void selectedAnnouncementIsAnalyzedOnceAndUnsupportedCandidatesAreFiltered() {
        OutputCapture output = new OutputCapture();
        AnnouncementAnalysis analysis = (announcement, zone) -> {
            assertSame(ANNOUNCEMENT, announcement);
            assertEquals(ZoneId.of("America/Toronto"), zone);
            return new AnnouncementAnalysis.Result("  Summary  ",
                    List.of(new AnnouncementAnalysis.Candidate("Join group", null, "Join your project group"),
                            new AnnouncementAnalysis.Candidate("Unrelated action", null, "Email the professor")),
                    List.of(new AnnouncementAnalysis.Candidate("Group deadline",
                            AcademicDueDate.on(java.time.LocalDate.of(2026, 11, 25)), "by November 25"),
                            new AnnouncementAnalysis.Candidate("Unsupported date", null, "by December 2")));
        };

        new SummarizeAnnouncementsInteractor(analysis, output, ZoneId.of("America/Toronto"), CLOCK)
                .execute(new SummarizeAnnouncementsInputData(ANNOUNCEMENT));

        assertNull(output.failure);
        assertNotNull(output.output);
        assertSame(ANNOUNCEMENT, output.output.announcement);
        assertEquals("Summary", output.output.analysis.summary);
        assertEquals(1, output.output.analysis.suggestedTasks.size());
        assertEquals("Join group", output.output.analysis.suggestedTasks.get(0).title);
        assertEquals(1, output.output.analysis.deadlineCandidates.size());
        assertEquals(CLOCK.instant(), output.output.retrievedAt);
    }

    @Test
    void missingSelectionFailsBeforeCallingAnalysis() {
        OutputCapture output = new OutputCapture();
        AnnouncementAnalysis unused = (announcement, zone) -> fail("Analysis must not run without a selection.");

        new SummarizeAnnouncementsInteractor(unused, output, ZoneOffset.UTC, CLOCK)
                .execute(new SummarizeAnnouncementsInputData(null));

        assertEquals(SummarizeAnnouncementsException.Code.INVALID_INPUT, output.failure);
        assertNull(output.output);
    }

    @Test
    void modelFailureIsMappedToSummarizerUnavailable() {
        OutputCapture output = new OutputCapture();
        AnnouncementAnalysis unavailable = (announcement, zone) -> {
            throw new AcademicAnalysisException(AcademicAnalysisException.Code.MODEL_UNAVAILABLE);
        };

        new SummarizeAnnouncementsInteractor(unavailable, output, ZoneOffset.UTC, CLOCK)
                .execute(new SummarizeAnnouncementsInputData(ANNOUNCEMENT));

        assertEquals(SummarizeAnnouncementsException.Code.SUMMARIZER_UNAVAILABLE, output.failure);
    }
}
