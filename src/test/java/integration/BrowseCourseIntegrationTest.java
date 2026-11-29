package integration;

import data_access.canvas.CanvasResourceGateway;
import org.junit.jupiter.api.Test;
import support.BrowseCanvasFixture;
import use_case.browse_course.BrowseCourseInteractor;
import use_case.browse_course.CourseNavigation.Section;
import use_case.find_resources.DiscoveryException;
import static org.junit.jupiter.api.Assertions.*;

class BrowseCourseIntegrationTest {
    @Test void canvasAuthorizationAndDirectoryFailuresAreIsolated() throws Exception {
        try (var canvas = new BrowseCanvasFixture()) {
            var origin = canvas.origin();
            var denied = new BrowseCourseInteractor(new CanvasResourceGateway(origin, "test-invalid"), origin);
            assertEquals(DiscoveryException.Code.PERMISSION_DENIED, assertThrows(DiscoveryException.class,
                    () -> denied.open(origin.resolve("/courses/43").toString())).getCode());

            var browse = new BrowseCourseInteractor(new CanvasResourceGateway(origin, "uc3-fixture"), origin);
            assertEquals("modules", browse.open(origin.resolve("/courses/43").toString()).defaultView());
            assertEquals(DiscoveryException.Code.PERMISSION_DENIED, assertThrows(DiscoveryException.class,
                    () -> browse.listSection(43, Section.FILES)).getCode());
            assertTrue(browse.listSection(43, Section.PAGES).entries.isEmpty());
            var module = browse.listSection(43, Section.MODULES).entries.get(0);
            assertEquals("Start Here", module.title);
            assertFalse(canvas.requests().contains("/api/v1/courses/43/modules/12/items"));
            var item = browse.listModuleItems(43, module.moduleId).entries.get(0);
            assertEquals(origin.resolve("/courses/43/files/7"), item.source);
        }
    }
}
