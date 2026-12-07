package integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import data_access.canvas.CanvasResourceGateway;
import data_access.deepseek.DeepSeekAcademicAnalysisGateway;
import entity.Announcement;
import use_case.academic_analysis.AcademicAnalysisException;
import use_case.academic_analysis.AnnouncementAnalysis;
import use_case.announcements.AnnouncementsException;

/** Optional authenticated smoke test; configure the Canvas environment variables to run it live. */
class LiveCanvasAnnouncementTest {
    @Test
    void readsAtLeastOneRealAnnouncementFromCanvas() throws AnnouncementsException {
        final String origin = System.getenv("CANVAS_ORIGIN");
        final String token = System.getenv("CANVAS_TOKEN");
        final String courseIdText = System.getenv("CANVAS_COURSE_ID");
        Assumptions.assumeTrue(origin != null && !origin.isBlank(), "CANVAS_ORIGIN is not configured");
        Assumptions.assumeTrue(token != null && !token.isBlank(), "CANVAS_TOKEN is not configured");
        Assumptions.assumeTrue(courseIdText != null && !courseIdText.isBlank(), "CANVAS_COURSE_ID is not configured");

        final long courseId = Long.parseLong(courseIdText);
        final LocalDate end = LocalDate.now();
        final LocalDate start = end.minusDays(365);
        final CanvasResourceGateway canvas = new CanvasResourceGateway(URI.create(origin), token);

        final List<Announcement> announcements = canvas.listAnnouncements(courseId, start, end);

        assertNotNull(announcements);
        assertFalse(announcements.isEmpty(), "Canvas returned no announcements in the last 365 days");
        System.out.printf("Canvas returned %d announcement(s) for course %d (%s to %s).%n",
                announcements.size(), courseId, start, end);
        for (Announcement announcement : announcements) {
            System.out.printf("\n[Announcement %s] %s | %s%nSource: %s%nBody: %s%n",
                    announcement.getId(), announcement.getTitle(), announcement.getTime(),
                    announcement.getSourceUrl(), Jsoup.parseBodyFragment(announcement.getContent()).text());
        }

        final Announcement first = announcements.get(0);
        assertEquals(courseId, first.getCourseId());
        assertFalse(first.getTitle().isBlank());
        assertTrue("https".equals(first.getSourceUrl().getScheme()));

        final String aiKey = System.getenv("DEEPSEEK_API_KEY");
        if (aiKey == null || aiKey.isBlank()) {
            System.out.println("\nUC5 analysis output: skipped (DEEPSEEK_API_KEY is not configured).");
            return;
        }
        try {
            final AnnouncementAnalysis.Result output = DeepSeekAcademicAnalysisGateway.fromEnvironment()
                    .analyze(first, ZoneId.of("America/Toronto"));
            System.out.println("\n[UC5 analysis output]");
            System.out.println("Summary: " + output.summary);
            System.out.println("Potential To-Do / deadline candidates:");
            output.deadlineCandidates.forEach(candidate -> {
                System.out.printf("- %s | due=%s | evidence=%s%n",
                        candidate.title, candidate.due, candidate.evidence);
            });
        }
        catch (AcademicAnalysisException exception) {
            throw new AssertionError("UC5 analysis failed: " + exception.getCode(), exception);
        }
    }
}
