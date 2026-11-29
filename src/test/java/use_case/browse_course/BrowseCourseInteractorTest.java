package use_case.browse_course;

import entity.Course;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import use_case.ask_page.PageContent;
import use_case.find_resources.DiscoveryException;
import static org.junit.jupiter.api.Assertions.*;

class BrowseCourseInteractorTest {
    private final URI origin = URI.create("https://canvas.example:8443");
    private final List<String> saved = new ArrayList<>();
    private final FakeGateway gateway = new FakeGateway();
    private final BrowseCourseInteractor interactor = new BrowseCourseInteractor(gateway, origin,
            new RecentCourses() {
                @Override public List<String> list() { return List.copyOf(saved); }
                @Override public void remember(URI course) { saved.add(course.toString()); }
            });

    @Test void openingVerifiesCourseAndRemembersOnlyCanonicalLink() throws Exception {
        assertEquals(42, interactor.open("  " + origin + "/courses/42/?view=home  ").course().getId());
        assertEquals(List.of(origin + "/courses/42"), interactor.recentCourses());
    }

    @Test void rejectsWrongOriginAndInvalidIdsBeforeAccessingGateway() {
        for (String url : List.of("https://other.example:8443/courses/42",
                "https://canvas.example/courses/42", origin + "/courses/0",
                origin + "/courses/9223372036854775808", origin + "/courses%2F42")) {
            assertEquals(DiscoveryException.Code.INVALID_INPUT,
                    assertThrows(DiscoveryException.class, () -> interactor.open(url)).getCode());
        }
        assertEquals(0, gateway.calls);
        assertTrue(saved.isEmpty());
    }

    @Test void previewsOnlySameCoursePagesAndSeparatelyRecognizesModules() throws Exception {
        assertEquals("week-one", interactor.follow(42, origin.resolve("/courses/42/pages/week-one")).slug);
        assertTrue(interactor.isModulesLink(42, origin.resolve("/courses/42/modules/")));
        for (String path : List.of("/courses/99/pages/other", "/courses/42/pages/a%2Fb",
                "/courses/42/modules", "/courses/42/files/1")) {
            assertFalse(interactor.canPreview(42, origin.resolve(path)));
            assertThrows(DiscoveryException.class, () -> interactor.follow(42, origin.resolve(path)));
        }
        assertEquals(1, gateway.calls);
    }

    private final class FakeGateway implements CourseBrowseGateway {
        int calls;
        @Override public Home readHome(long id) {
            calls++;
            return new Home(new Course(id, "Design", "CSC"), "modules", origin.resolve("/courses/" + id), null, null);
        }
        @Override public PageContent readCoursePage(long id, String slug) {
            calls++;
            return new PageContent(id, slug, "Week One", "Notes", origin.resolve("/courses/" + id + "/pages/" + slug));
        }
        @Override public CourseNavigation.Listing listSection(long id, CourseNavigation.Section section) {
            throw new AssertionError("Unexpected directory request");
        }
        @Override public CourseNavigation.Listing listModuleItems(long id, long moduleId) {
            throw new AssertionError("Unexpected module request");
        }
    }
}
