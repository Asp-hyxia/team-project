package use_case.browse_course;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import entity.Course;
import use_case.ask_page.PageContent;
import use_case.find_resources.DiscoveryException;

class BrowseCourseInteractorTest {
    private final URI origin = URI.create("https://canvas.example:8443");
    private final List<String> saved = new ArrayList<>();
    private final FakeGateway gateway = new FakeGateway();
    private final BrowseCourseInteractor interactor =
            new BrowseCourseInteractor(
                    gateway,
                    origin,
                    new RecentCourses() {
                        @Override
                        public List<String> list() {
                            return List.copyOf(saved);
                        }

                        @Override
                        public void remember(URI course) {
                            saved.add(course.toString());
                        }
                    });

    @Test
    void openingVerifiesCourseAndRemembersOnlyCanonicalLink() throws Exception {
        assertEquals(42, interactor.open("  " + origin + "/courses/42/?view=home  ").courseId);
        assertEquals(List.of(origin + "/courses/42"), interactor.recentCourses());
    }

    @Test
    void opensACourseWithoutSavingHistoryWhenNoHistoryStoreIsConfigured() throws Exception {
        final BrowseCourseInteractor browser = new BrowseCourseInteractor(gateway, origin);

        assertEquals(42, browser.open(42).courseId);
        assertEquals(1, gateway.calls);
        assertTrue(browser.recentCourses().isEmpty());
    }

    @Test
    void rejectsAnInvalidFavoriteIdBeforeReadingOrRememberingTheCourse() {
        final DiscoveryException failure =
                assertThrows(DiscoveryException.class, () -> interactor.open(0));

        assertEquals(DiscoveryException.Code.INVALID_INPUT, failure.getCode());
        assertEquals(0, gateway.calls);
        assertTrue(interactor.recentCourses().isEmpty());
    }

    @Test
    void rejectsWrongOriginAndInvalidIdsBeforeAccessingGateway() {
        for (String url :
                List.of(
                        "https://other.example:8443/courses/42",
                        "https://canvas.example/courses/42",
                        origin + "/courses/0",
                        origin + "/courses/9223372036854775808",
                        origin + "/courses%2F42")) {
            assertEquals(
                    DiscoveryException.Code.INVALID_INPUT,
                    assertThrows(DiscoveryException.class, () -> interactor.open(url)).getCode());
        }
        assertEquals(0, gateway.calls);
        assertTrue(saved.isEmpty());
    }

    @Test
    void previewsOnlySameCoursePagesAndSeparatelyRecognizesModules() throws Exception {
        assertEquals(
                "week-one",
                interactor.follow(42, origin.resolve("/courses/42/pages/week-one")).slug);
        assertTrue(interactor.isModulesLink(42, origin.resolve("/courses/42/modules/")));
        for (String path :
                List.of(
                        "/courses/99/pages/other",
                        "/courses/42/pages/a%2Fb",
                        "/courses/42/modules",
                        "/courses/42/files/1")) {
            assertFalse(interactor.canPreview(42, origin.resolve(path)));
            assertThrows(
                    DiscoveryException.class, () -> interactor.follow(42, origin.resolve(path)));
        }
        assertEquals(1, gateway.calls);
    }

    @Test
    void scansEachPageOnceAndContinuesAfterAnInaccessiblePage() throws Exception {
        gateway.moduleEntries =
                List.of(
                        moduleEntry("Notes", "/courses/42/pages/notes"),
                        moduleEntry("Duplicate notes link", "/courses/42/pages/notes"),
                        moduleEntry("Locked Page", "/courses/42/pages/locked"),
                        moduleEntry("Handouts", "/courses/42/pages/handouts"),
                        moduleEntry("Direct PDF", "/courses/42/files/8"));

        final var scan = interactor.scanModuleAttachments(42, 12);

        assertEquals(List.of("notes", "locked", "handouts"), gateway.attemptedPages);
        assertEquals(List.of("notes", "handouts"), gateway.readablePages);
        assertEquals(2, scan.scanned);
        assertEquals(1, scan.unavailable);
    }

    private CourseNavigation.Entry moduleEntry(String title, String path) {
        return new CourseNavigation.Entry(title, 0, 0, origin.resolve(path));
    }

    private final class FakeGateway implements CourseBrowseGateway {
        int calls;
        private List<CourseNavigation.Entry> moduleEntries;
        private final List<String> attemptedPages = new ArrayList<>();
        private final List<String> readablePages = new ArrayList<>();

        @Override
        public Home readHome(long id) {
            calls++;
            return new Home(
                    new Course(id, "Design", "CSC"),
                    "modules",
                    origin.resolve("/courses/" + id),
                    null,
                    null);
        }

        @Override
        public PageContent readCoursePage(long id, String slug) throws DiscoveryException {
            calls++;
            attemptedPages.add(slug);
            if ("locked".equals(slug)) {
                throw new DiscoveryException(DiscoveryException.Code.PERMISSION_DENIED);
            }
            readablePages.add(slug);
            return new PageContent(
                    id,
                    slug,
                    "Week One",
                    "Notes",
                    origin.resolve("/courses/" + id + "/pages/" + slug));
        }

        @Override
        public CourseNavigation.Listing listSection(long id, CourseNavigation.Section section) {
            throw new AssertionError("Unexpected directory request");
        }

        @Override
        public CourseNavigation.Listing listModuleItems(long id, long moduleId) {
            if (moduleEntries == null) {
                throw new AssertionError("Unexpected module request");
            }
            assertEquals(42, id);
            assertEquals(12, moduleId);
            return new CourseNavigation.Listing(moduleEntries, List.of());
        }
    }
}
