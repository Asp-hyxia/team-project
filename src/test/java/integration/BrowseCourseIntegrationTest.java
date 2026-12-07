package integration;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import data_access.canvas.CanvasCourseContentGateway;
import data_access.canvas.CanvasResourceGateway;
import data_access.mcp.HttpMcpToolGateway;
import data_access.mcp.McpCourseContentGateway;
import infrastructure.mcp.CanvasMcpServer;
import support.BrowseCanvasFixture;
import use_case.browse_course.BrowseCourseInteractor;
import use_case.browse_course.CourseNavigation.Section;
import use_case.find_resources.DiscoveryException;
import use_case.question_answering.CourseContentGateway;
import use_case.question_answering.CourseQuestionException;

class BrowseCourseIntegrationTest {
    @Test void mcpExposesSharedCatalogAndReadsTheSelectedPage() throws Exception {
        try (var canvas = new BrowseCanvasFixture()) {
            final var gateway = new CanvasResourceGateway(canvas.origin(), "uc3-fixture");
            try (var server = new CanvasMcpServer(gateway, gateway,
                    new CanvasCourseContentGateway(gateway), "mcp-fixture")) {
                final var tools = new HttpMcpToolGateway(server.getEndpoint(), "mcp-fixture",
                        Set.of("list_content", "read_content"));
                assertEquals(2, tools.listTools().size());
                final var catalog = tools.callTool("list_content", Map.of("course_id", 42));
                assertEquals(4, ((List<?>) catalog.get("items")).size());
                final var page = tools.callTool("read_content", Map.of("course_id", 42, "content_id", "notes"));
                assertEquals("notes", ((Map<?, ?>) page.get("resource")).get("id"));
                assertTrue(page.get("text").toString().contains("Bring your notes."));
                final var section = tools.callTool("list_content", Map.of("course_id", 42, "parent_id", "module/12", "cursor", "1"));
                assertEquals(2, ((List<?>) section.get("items")).size());
                final var pdf = new McpCourseContentGateway(tools).readPdf(42, "file/7");
                assertEquals("Read the syllabus.", pdf.text);
                assertEquals("%PDF", new String(pdf.bytes(), 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
            }
        }
    }

    @Test void sharedCatalogDeduplicatesAndReadsOnlyTheSelectedPage() throws Exception {
        try (var canvas = new BrowseCanvasFixture()) {
            final CourseContentGateway content = new CanvasCourseContentGateway(
                    new CanvasResourceGateway(canvas.origin(), "uc3-fixture"));
            final var listing = content.listContent(42);
            assertTrue(listing.getWarnings().isEmpty());
            assertEquals(List.of("welcome", "notes", "file/7", "modules/items/18"),
                    listing.getResources().stream().map(entity.CourseResource::getId)
                            .collect(java.util.stream.Collectors.toList()));
            assertEquals(List.of("Home", "PAGES", "Modules / Week 10 #13 @2"),
                    listing.getResources().get(0).getLocations());
            assertTrue(listing.getResources().get(1).getLocations().contains("Home"));
            assertEquals(List.of("FILES", "Modules / Start Here #12 @0"), listing.getResources().get(2).getLocations());
            assertFalse(canvas.requests().contains("/api/v1/courses/42/pages/notes"));
            assertEquals("Notes", content.readContent(42, "notes").resource.getTitle());
            assertTrue(content.readContent(42, "notes").text.contains("Bring your notes."));
            assertEquals(CourseQuestionException.Code.INVALID_INPUT, assertThrows(CourseQuestionException.class,
                    () -> content.readContent(42, "file/nope")).getCode());
        }
    }

    @Test void mcpUsesCanvasAccessForNewToolsAndNeverReadsLockedOrCrossCourseItems() throws Exception {
        try (var canvas = new BrowseCanvasFixture()) {
            final var gateway = new CanvasResourceGateway(canvas.origin(), "uc3-fixture");
            try (var server = new CanvasMcpServer(gateway, gateway,
                    new CanvasCourseContentGateway(gateway), "mcp-fixture")) {
                final var tools = new HttpMcpToolGateway(server.getEndpoint(), "mcp-fixture",
                        Set.of("read_content", "read_page"));
                final var page = tools.callTool("read_content", Map.of("course_id", 43, "content_id", "schedule"));
                assertTrue(page.get("text").toString().contains("Lecture schedule"));
                assertEquals(DiscoveryException.Code.PERMISSION_DENIED, assertThrows(DiscoveryException.class,
                        () -> tools.callTool("read_page", Map.of("course_id", 43, "page_slug", "schedule"))).getCode());
                assertEquals(DiscoveryException.Code.PERMISSION_DENIED, assertThrows(DiscoveryException.class,
                        () -> tools.callTool("read_content", Map.of("course_id", 42, "content_id", "locked"))).getCode());
                assertThrows(DiscoveryException.class,
                        () -> tools.callTool("read_content", Map.of("course_id", 43, "content_id", "file/7")));
                assertFalse(canvas.requests().contains("/courses/42/files/7/download"));
            }
        }
    }

    @Test void canvasAuthorizationAndDirectoryFailuresAreIsolated() throws Exception {
        try (var canvas = new BrowseCanvasFixture()) {
            final var origin = canvas.origin();
            final var denied = new BrowseCourseInteractor(new CanvasResourceGateway(origin, "test-invalid"), origin);
            assertEquals(DiscoveryException.Code.PERMISSION_DENIED, assertThrows(DiscoveryException.class,
                    () -> denied.open(origin.resolve("/courses/43").toString())).getCode());

            final var browse = new BrowseCourseInteractor(new CanvasResourceGateway(origin, "uc3-fixture"), origin);
            assertEquals("modules", browse.open(origin.resolve("/courses/43").toString()).defaultView);
            assertEquals(DiscoveryException.Code.PERMISSION_DENIED, assertThrows(DiscoveryException.class,
                    () -> browse.listSection(43, Section.FILES)).getCode());
            assertTrue(browse.listSection(43, Section.PAGES).entries.isEmpty());
            final var module = browse.listSection(43, Section.MODULES).entries.get(0);
            assertEquals("Start Here", module.title);
            assertFalse(canvas.requests().contains("/api/v1/courses/43/modules/12/items"));
            final var item = browse.listModuleItems(43, module.moduleId).entries.get(0);
            assertEquals(origin.resolve("/courses/43/files/7"), item.source);
        }
    }
}
