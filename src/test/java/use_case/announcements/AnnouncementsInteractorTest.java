package use_case.announcements;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import entity.Announcement;

class AnnouncementsInteractorTest {
    private static final long COURSE = 42;
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T12:00:00Z"), ZONE);
    private static final Announcement ANNOUNCEMENT = new Announcement("a1", COURSE, "STA237", "STA237",
            Instant.parse("2026-12-01T15:00:00Z"), "Project update", "<p>Submit by December 15.</p>",
            URI.create("https://canvas.example.edu/courses/42/discussion_topics/1"));

    @Test
    void loadsTrailingYearCachesAnnouncementsAndPresentsPlainText() {
        final Gateway gateway = new Gateway();
        final Catalog catalog = new Catalog();
        final OutputCapture output = new OutputCapture();

        new AnnouncementsInteractor(gateway, catalog, new Extractor(), output, CLOCK)
                .execute(new AnnouncementsInputData(COURSE));

        assertTrue(output.loading);
        assertNull(output.failure);
        assertEquals(COURSE, gateway.courseId);
        assertEquals(LocalDate.of(2026, 12, 5), gateway.end);
        assertEquals(LocalDate.of(2025, 12, 5), gateway.start);
        assertEquals(List.of(ANNOUNCEMENT), catalog.cached);

        assertEquals(1, output.output.announcements.size());
        final AnnouncementsOutputData.AnnouncementSummary summary = output.output.announcements.get(0);
        assertEquals("Project update", summary.title);
        assertEquals("https://canvas.example.edu/courses/42/discussion_topics/1", summary.url);
        assertEquals(Instant.parse("2026-12-01T15:00:00Z"), summary.postedAt);
        assertEquals("Submit by December 15.", summary.plainText);
    }

    @Test
    void invalidCourseFailsBeforeCallingTheGateway() {
        final Gateway gateway = new Gateway();
        final OutputCapture output = new OutputCapture();

        new AnnouncementsInteractor(gateway, new Catalog(), new Extractor(), output, CLOCK)
                .execute(new AnnouncementsInputData(0));

        assertEquals(AnnouncementsException.Code.INVALID_INPUT, output.failure);
        assertFalse(output.loading);
        assertNull(gateway.end);
    }

    @Test
    void gatewayFailureCodeIsPreserved() {
        final Gateway gateway = new Gateway();
        gateway.failure = new AnnouncementsException(AnnouncementsException.Code.PERMISSION_DENIED);
        final OutputCapture output = new OutputCapture();

        new AnnouncementsInteractor(gateway, new Catalog(), new Extractor(), output, CLOCK)
                .execute(new AnnouncementsInputData(COURSE));

        assertEquals(AnnouncementsException.Code.PERMISSION_DENIED, output.failure);
        assertNull(output.output);
    }

    @Test
    void nullGatewayResponseDoesNotReplaceTheCatalog() {
        final Gateway gateway = new Gateway();
        gateway.result = null;
        final Catalog catalog = new Catalog();
        catalog.replaceAll(List.of(ANNOUNCEMENT));
        final OutputCapture output = new OutputCapture();

        new AnnouncementsInteractor(gateway, catalog, new Extractor(), output, ZONE)
                .execute(new AnnouncementsInputData(COURSE));

        assertEquals(AnnouncementsException.Code.INVALID_RESPONSE, output.failure);
        assertNull(output.output);
        assertEquals(List.of(ANNOUNCEMENT), catalog.cached);
    }

    private static final class Gateway implements AnnouncementGateway {
        private long courseId;
        private LocalDate start;
        private LocalDate end;
        private List<Announcement> result = List.of(ANNOUNCEMENT);
        private AnnouncementsException failure;

        @Override
        public List<Announcement> listAnnouncements(long requestedCourseId, LocalDate startDate, LocalDate endDate)
                throws AnnouncementsException {
            this.courseId = requestedCourseId;
            this.start = startDate;
            this.end = endDate;
            if (failure != null) {
                throw failure;
            }
            return result;
        }
    }

    private static final class Catalog implements AnnouncementCatalog {
        private List<Announcement> cached = List.of();

        @Override
        public void replaceAll(List<Announcement> announcements) {
            cached = List.copyOf(announcements);
        }

        @Override
        public Optional<Announcement> findBySourceUrl(String sourceUrl) {
            return cached.stream()
                    .filter(announcement -> announcement.getSourceUrl().toString().equals(sourceUrl))
                    .findFirst();
        }
    }

    private static final class Extractor implements AnnouncementTextExtractor {
        @Override
        public String plainText(String html) {
            return html.replace("<p>", "").replace("</p>", "");
        }
    }

    private static final class OutputCapture implements AnnouncementsOutputBoundary {
        private boolean loading;
        private AnnouncementsOutputData output;
        private AnnouncementsException.Code failure;

        @Override public void presentLoading() {
            loading = true;
        }

        @Override public void present(AnnouncementsOutputData presented) {
            this.output = presented;
        }

        @Override public void presentFailure(AnnouncementsException.Code code) {
            this.failure = code;
        }
    }
}
