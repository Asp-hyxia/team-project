package data_access.canvas;

import static org.junit.jupiter.api.Assertions.*;

import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.*;

import com.sun.net.httpserver.HttpServer;
import data_access.mcp.HttpMcpToolGateway;
import infrastructure.mcp.CanvasMcpServer;
import support.BrowseCanvasFixture;
import use_case.announcements.AnnouncementGateway;
import use_case.announcements.AnnouncementsException;
import use_case.browse_course.CourseNavigation.Section;
import use_case.deadline_briefing.DeadlineGateway;
import use_case.deadline_briefing.DeadlineReadException;
import use_case.find_resources.*;

class CanvasResourceGatewayTest {
    private HttpServer server;
    private CanvasResourceGateway gateway;
    private String pages = "[{\"url\":\"project-timeline\",\"title\":\"Project Timeline\"}]";
    private String files = "[{\"id\":2,\"display_name\":\"Notes.pdf\",\"url\":\"https://signed.invalid/?secret=never-return\"}]";
    private int pagesStatus = 200;
    private int filesStatus = 200;
    private String singlePage = "{\"url\":\"timeline\",\"title\":\"Timeline\",\"body\":\"<p>Due Friday.</p>\",\"published\":true}";
    private int singleStatus = 200;
    private int frontStatus = 200;
    private int announcementsStatus = 200;
    private int assignmentsStatus = 200;
    private String announcementContext = "course_1";
    private String next;
    private final AtomicInteger calls = new AtomicInteger();

    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            assertEquals("GET", exchange.getRequestMethod());
            assertEquals("Bearer test-canvas-only", exchange.getRequestHeaders().getFirst("Authorization"));
            final String path = exchange.getRequestURI().getPath();
            int status = 200; final String body;
            if (path.equals("/api/v1/courses")) { body = "[{\"id\":1}]"; }
            else if (path.equals("/api/v1/announcements")) {
                final String query = exchange.getRequestURI().getQuery();
                assertTrue(query.contains("context_codes[]=course_1"));
                assertTrue(query.contains("active_only=true"));
                body = "[{\"id\":71,\"context_code\":\"" + announcementContext + "\","
                        + "\"posted_at\":\"2026-11-30T04:59:00Z\",\"title\":\"Course update\",\"message\":\"<p>Notes</p>\"},"
                        + "{\"id\":72,\"context_code\":\"course_1\",\"posted_at\":\"2026-11-30T05:00:00Z\","
                        + "\"title\":\"Next day\",\"message\":\"Tomorrow\"}]";
                status = announcementsStatus;
            }
            else if (path.equals("/api/v1/courses/1/assignments")) {
                assertTrue(exchange.getRequestURI().getQuery().contains("override_assignment_dates=true"));
                body = "[{\"id\":31,\"course_id\":1,\"name\":\"Second\",\"due_at\":\"2026-12-08T15:00:00Z\"},"
                        + "{\"id\":32,\"course_id\":1,\"name\":\"First\",\"due_at\":\"2026-12-01T10:00:00-05:00\"},"
                        + "{\"id\":33,\"course_id\":1,\"name\":\"Undated\",\"due_at\":null},"
                        + "{\"id\":34,\"course_id\":1,\"name\":\"Draft\",\"due_at\":\"2026-11-20T10:00:00Z\",\"published\":false}]";
                status = assignmentsStatus;
            }
            else if (path.equals("/api/v1/courses/1")) {
                body = "{\"id\":1,\"name\":\"Design\",\"course_code\":\"STA237\",\"default_view\":\"wiki\"}";
            }
            else if (path.equals("/api/v1/courses/2")) {
                body = "{\"id\":2,\"name\":\"Lectures\",\"default_view\":\"modules\"}";
            }
            else if (path.equals("/api/v1/courses/1/front_page")) { body = singlePage; status = frontStatus; }
            else if (path.endsWith("/tabs")) {
                body = "[{\"id\":\"home\",\"label\":\"Home\",\"html_url\":\"/courses/1\"},"
                        + "{\"id\":\"files\",\"label\":\"Files\",\"html_url\":\"/courses/1/files\",\"hidden\":true},"
                        + "{\"id\":\"syllabus\",\"label\":\"Syllabus\",\"html_url\":\"/courses/1/assignments/syllabus\"}]";
            }
            else if (path.endsWith("/modules")) {
                body = "[{\"id\":29,\"name\":\"Start Here\"},{\"id\":3,\"name\":\"Week One\"},"
                        + "{\"id\":9,\"name\":\"Draft\",\"published\":false}]";
            }
            else if (path.endsWith("/modules/29/items")) {
                if (exchange.getRequestURI().getQuery().equals("page=2")) {
                    body = "[{\"id\":10,\"title\":\"Syllabus\",\"type\":\"File\",\"content_id\":21}]";
                }
                else {
                    final String link = "http://127.0.0.1:" + server.getAddress().getPort() + path + "?page=2";
                    exchange.getResponseHeaders().add("Link", "<" + link + ">; rel=\"next\"");
                    body = "[{\"type\":\"SubHeader\",\"title\":\"Readings\"},"
                        + "{\"id\":14,\"title\":\"Timeline\",\"type\":\"Page\",\"page_url\":\"timeline\",\"indent\":1}]";
                }
            }
            else if (path.endsWith("favorites/courses")) {
                body = "[{\"id\":1,\"name\":\"Design\",\"course_code\":\"CSC207\",\"workflow_state\":\"available\"},"
                        + "{\"id\":2,\"name\":\"Inactive\",\"workflow_state\":\"available\"}]";
            }
            else if (path.endsWith("/pages")) {
                body = pages; status = pagesStatus;
                if (next != null && !exchange.getRequestURI().getQuery().contains("page=2")) {
                    exchange.getResponseHeaders().add("Link", "<" + next + ">; rel=\"next\"");
                }
            }
            else if (path.endsWith("/pages/timeline")) { body = singlePage; status = singleStatus; }
            else { body = files; status = filesStatus; }
            final byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length); exchange.getResponseBody().write(bytes); exchange.close();
        });
        server.start(); gateway = new CanvasResourceGateway(URI.create("http://127.0.0.1:" + server.getAddress().getPort()), "test-canvas-only");
    }

    @AfterEach void stop() {
        server.stop(0);
    }

    @Test void stalledPdfBodyTimesOutAndMcpCanStillReadAPage() throws Exception {
        final var releasePdf = new CountDownLatch(1);
        try (var canvas = new BrowseCanvasFixture(releasePdf)) {
            final var timed = new CanvasResourceGateway(canvas.origin(), "uc3-fixture", HttpClient.newHttpClient(),
                    Duration.ofMillis(700));
            try (var mcp = new CanvasMcpServer(timed, timed, new CanvasCourseContentGateway(timed), "mcp-fixture")) {
                final var tools = new HttpMcpToolGateway(mcp.getEndpoint(), "mcp-fixture", Set.of("read_content"));
                assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
                    assertEquals(DiscoveryException.Code.UNAVAILABLE, assertThrows(DiscoveryException.class,
                            () -> tools.callTool("read_content", Map.of("course_id", 42, "content_id", "file/7"))).getCode());
                    assertTrue(canvas.requests().contains("/courses/42/files/7/download"));
                    final var page = tools.callTool("read_content", Map.of("course_id", 42, "content_id", "notes"));
                    assertTrue(page.get("text").toString().contains("Bring your notes."));
                });
            }
            finally {
                releasePdf.countDown();
            }
        }
    }

    @Test void announcementsUseRanContractAndIncludeTheEntireTorontoEndDate() throws Exception {
        final AnnouncementGateway announcements = gateway;
        final LocalDate date = LocalDate.of(2026, 11, 29);
        final var result = announcements.listAnnouncements(1, date, date);
        assertEquals(1, result.size());
        assertEquals("Course update", result.get(0).getTitle());
        assertEquals("STA237", result.get(0).getCourseCode());
        assertEquals("<p>Notes</p>", result.get(0).getContent());
        assertEquals("/courses/1/discussion_topics/71", result.get(0).getSourceUrl().getPath());

        announcementContext = "course_2";
        assertEquals(AnnouncementsException.Code.INVALID_RESPONSE,
                assertThrows(AnnouncementsException.class,
                        () -> announcements.listAnnouncements(1, date, date)).getCode());
        announcementsStatus = 403;
        assertEquals(AnnouncementsException.Code.PERMISSION_DENIED,
                assertThrows(AnnouncementsException.class,
                        () -> announcements.listAnnouncements(1, date, date)).getCode());
    }

    @Test void assignmentDeadlineContractReturnsSortedPublishedDatedItems() throws Exception {
        final DeadlineGateway assignments = gateway;
        final var result = assignments.listAssignmentDeadlines(1);
        assertEquals(2, result.size());
        assertEquals(32L, result.get(0).getId());
        assertEquals(Instant.parse("2026-12-01T15:00:00Z"), result.get(0).getDueAt());
        assertEquals("/courses/1/assignments/32", result.get(0).getSourceUrl().getPath());

        assignmentsStatus = 403;
        assertEquals(DeadlineReadException.Code.PERMISSION_DENIED, assertThrows(DeadlineReadException.class,
                () -> assignments.listAssignmentDeadlines(1)).getCode());
    }

    @Test void courseNavigationKeepsVisibleTabsAndTheirCanvasLinks() throws Exception {
        final var tabs = gateway.readHome(1).tabs();
        assertEquals(List.of("Home", "Syllabus"), tabs.stream().map(tab -> tab.title)
                .collect(java.util.stream.Collectors.toList()));
        assertEquals("/courses/1/assignments/syllabus", tabs.get(1).source.getPath());
    }

    @Test void findsModulesWithoutItemsAndPreservesOrderAcrossItemPages() throws Exception {
        final var modules = gateway.listSection(2, Section.MODULES);
        assertEquals(1, calls.get());
        assertEquals("Start Here", modules.entries.get(0).title);
        assertEquals("Week One", modules.entries.get(1).title);
        assertEquals(2, modules.entries.size());
        final var items = gateway.listModuleItems(2, 29);
        assertEquals(3, calls.get());
        assertNull(items.entries.get(0).source);
        assertEquals(1, items.entries.get(1).indent);
        assertEquals("/courses/2/pages/timeline", items.entries.get(1).source.getPath());
        assertEquals("/courses/2/files/21", items.entries.get(2).source.getPath());
    }

    @Test void browsingDirectoriesIsIndependentOfFavoritesAndReportsDeniedSeparatelyFromEmpty() throws Exception {
        pages = "[]";
        filesStatus = 403;
        assertTrue(gateway.listSection(2, Section.PAGES).entries.isEmpty());
        assertEquals(DiscoveryException.Code.PERMISSION_DENIED,
                assertThrows(DiscoveryException.class, () -> gateway.listSection(2, Section.FILES)).getCode());
        assertEquals(2, calls.get());
    }

    @Test void reopeningRemembersOnlyTheVerifiedCanonicalCourseLink() throws Exception {
        final URI origin = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        final List<String> saved = new java.util.ArrayList<>();
        final var browser = new use_case.browse_course.BrowseCourseInteractor(gateway, origin,
                new use_case.browse_course.RecentCourses() {
                    @Override public List<String> list() {
                        return List.copyOf(saved);
                    }
                    @Override public void remember(URI course) {
                        if (!saved.contains(course.toString())) {
                            saved.add(course.toString());
                        }
                    }
                });
        final String link = origin.resolve("/courses/2").toString();
        browser.open(link + "?extra=ignored");
        assertEquals(List.of(link), browser.recentCourses());
        assertEquals(2, browser.open(browser.recentCourses().get(0)).courseId);
    }

    @Test void opensWikiHomeAndOnlyFollowsSameCourseCanvasPages() throws Exception {
        final URI origin = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        final var browser = new use_case.browse_course.BrowseCourseInteractor(gateway, origin);
        final var home = browser.open(origin.resolve("/courses/1").toString());
        assertEquals("Design", home.courseName);
        assertEquals("Timeline", home.frontPage.title);
        assertEquals(home.frontPage.text, browser.follow(1, origin.resolve("/courses/1/pages/timeline")).text);
        assertThrows(DiscoveryException.class, () -> browser.follow(1, origin.resolve("/courses/2/pages/timeline")));
        assertThrows(DiscoveryException.class, () -> browser.open("https://other.invalid/courses/1"));
        assertEquals(4, calls.get());
    }

    @Test void inaccessibleHomeKeepsCourseLinkAndModulesSkipFrontPage() throws Exception {
        frontStatus = 403;
        final var home = gateway.readHome(1);
        assertNull(home.frontPage());
        assertEquals("/courses/1", home.source().getPath());
        assertEquals(DiscoveryException.Code.PERMISSION_DENIED, home.frontPageFailure());
        assertEquals("modules", gateway.readHome(2).defaultView());
        assertEquals(8, calls.get());
    }

    @Test void currentScopeAndCanonicalSourcesExcludeSignedUrls() throws Exception {
        assertEquals(1, gateway.listCourses().size());
        final ResourceListing result = gateway.listResources(1);
        assertEquals(2, result.getResources().size());
        assertEquals("https://127.0.0.1/courses/1/files/2", result.getResources().get(1).getSourceUrl().toString());
        assertTrue(result.getWarnings().isEmpty());
        assertEquals(DiscoveryException.Code.PERMISSION_DENIED,
                assertThrows(DiscoveryException.class, () -> gateway.listResources(2)).getCode());
    }

    @Test void followsCanvasPagination() throws Exception {
        next = "http://127.0.0.1:" + server.getAddress().getPort() + "/api/v1/courses/1/pages?page=2";
        assertEquals(3, gateway.listResources(1).getResources().size());
    }

    @Test void neverForwardsTokenToExternalPaginationLinks() {
        next = "https://untrusted.invalid/api/v1/courses/1/pages?page=2";
        assertEquals(DiscoveryException.Code.INVALID_RESPONSE, assertThrows(DiscoveryException.class, () -> gateway.listResources(1)).getCode());
        assertEquals(3, calls.get());
    }

    @Test void rejectsPaginationIntoDifferentApiRoute() {
        next = "http://127.0.0.1:" + server.getAddress().getPort() + "/api/v1/users/self/profile";
        assertEquals(DiscoveryException.Code.INVALID_RESPONSE, assertThrows(DiscoveryException.class, () -> gateway.listResources(1)).getCode());
    }

    @Test void directoryDenialIsPartialRatherThanEmptySuccess() throws Exception {
        pagesStatus = 403;
        final ResourceListing result = gateway.listResources(1);
        assertEquals(1, result.getResources().size());
        assertTrue(result.getWarnings().get(0).contains("PERMISSION_DENIED"));
    }

    @Test void bothDeniedIsTypedFailure() {
        pagesStatus = 403; filesStatus = 401;
        assertEquals(DiscoveryException.Code.PERMISSION_DENIED, assertThrows(DiscoveryException.class, () -> gateway.listResources(1)).getCode());
    }

    @Test void malformedPayloadIsNotAnEmptySearch() {
        pages = "{\"error\":\"bad\"}";
        assertEquals(DiscoveryException.Code.INVALID_RESPONSE, assertThrows(DiscoveryException.class, () -> gateway.listResources(1)).getCode());
    }

    @Test void lockedAndUnpublishedMetadataIsExcluded() throws Exception {
        pages = "[{\"url\":\"locked\",\"title\":\"Hidden\",\"locked_for_user\":true}, {\"url\":\"draft\",\"title\":\"Draft\",\"published\":false}]";
        files = "[{\"id\":2,\"display_name\":\"Hidden\",\"hidden_for_user\":true}]";
        assertTrue(gateway.listResources(1).getResources().isEmpty());
    }

    @Test void unavailableSectionPreservesOtherResults() throws Exception {
        filesStatus = 503;
        assertTrue(gateway.listResources(1).getWarnings().get(0).contains("UNAVAILABLE"));
    }

    @Test void refusesInsecureRemoteOriginsAndEmbeddedCredentials() {
        for (String origin : List.of("http://example.edu", "https://user@example.edu", "https://example.edu/path", "https://example.edu?token=x")) {
            assertThrows(IllegalArgumentException.class, () -> new CanvasResourceGateway(URI.create(origin), "test"));
        }
    }

    @Test void readsAuthorizedPageBodyAndBuildsCanonicalSource() throws Exception {
        final use_case.ask_page.PageContent page = gateway.readPage(1, "timeline");
        assertEquals("<p>Due Friday.</p>", page.text);
        assertEquals("https://127.0.0.1/courses/1/pages/timeline", page.source.toString());
    }

    @Test void rejectsUnauthorizedLockedAndMismatchedPages() {
        assertEquals(use_case.ask_page.AskPageException.Code.PERMISSION_DENIED,
                assertThrows(use_case.ask_page.AskPageException.class, () -> gateway.readPage(2, "timeline")).getCode());
        singlePage = "{\"url\":\"timeline\",\"locked_for_user\":true}";
        assertEquals(use_case.ask_page.AskPageException.Code.PERMISSION_DENIED,
                assertThrows(use_case.ask_page.AskPageException.class, () -> gateway.readPage(1, "timeline")).getCode());
        singlePage = "{\"url\":\"other\",\"body\":\"Wrong page\"}";
        assertEquals(use_case.ask_page.AskPageException.Code.INVALID_RESPONSE,
                assertThrows(use_case.ask_page.AskPageException.class, () -> gateway.readPage(1, "timeline")).getCode());
    }

    @Test void classifiesPageHttpFailuresAndRejectsPathTraversal() {
        singleStatus = 403;
        assertEquals(use_case.ask_page.AskPageException.Code.PERMISSION_DENIED,
                assertThrows(use_case.ask_page.AskPageException.class, () -> gateway.readPage(1, "timeline")).getCode());
        singleStatus = 404;
        assertEquals(use_case.ask_page.AskPageException.Code.PAGE_UNAVAILABLE,
                assertThrows(use_case.ask_page.AskPageException.class, () -> gateway.readPage(1, "timeline")).getCode());
        final int before = calls.get();
        assertEquals(use_case.ask_page.AskPageException.Code.INVALID_INPUT,
                assertThrows(use_case.ask_page.AskPageException.class, () -> gateway.readPage(1, "../private")).getCode());
        assertEquals(before, calls.get());
    }

}
