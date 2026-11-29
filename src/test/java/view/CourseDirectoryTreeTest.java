package view;

import interface_adapter.browse_course.BrowseCourseController;
import interface_adapter.browse_course.BrowseCoursePresenter;
import interface_adapter.browse_course.BrowseCourseViewModel;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import use_case.ask_page.PageContent;
import use_case.browse_course.BrowseCourseInteractor;
import use_case.browse_course.CourseBrowseGateway;
import use_case.browse_course.CourseNavigation;
import use_case.find_resources.DiscoveryException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourseDirectoryTreeTest {
    @Test void moduleItemsLoadOnExpansionAndRetryOnlyWhenReopened() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<String> calls = new ArrayList<>();
            CourseBrowseGateway gateway = new CourseBrowseGateway() {
                @Override public Home readHome(long id) { throw new AssertionError(); }
                @Override public PageContent readCoursePage(long id, String slug) { throw new AssertionError(); }
                @Override public CourseNavigation.Listing listSection(long courseId, CourseNavigation.Section section) {
                    calls.add(section.name());
                    return new CourseNavigation.Listing(
                            List.of(new CourseNavigation.Entry("Start Here", 21, 0, null)), List.of());
                }
                @Override public CourseNavigation.Listing listModuleItems(long courseId, long moduleId)
                        throws DiscoveryException {
                    calls.add("items-" + moduleId);
                    if (calls.size() == 2) { throw new DiscoveryException(DiscoveryException.Code.PERMISSION_DENIED); }
                    return new CourseNavigation.Listing(List.of(), List.of());
                }
            };
            BrowseCourseController controller = new BrowseCourseController(
                    new BrowseCourseInteractor(gateway, URI.create("https://canvas.example")),
                    new BrowseCoursePresenter(new BrowseCourseViewModel()), Runnable::run, Runnable::run);
            CourseDirectoryTree tree = new CourseDirectoryTree(controller, (url, preview) -> { });
            tree.showCourse(1, true, false);
            assertEquals(List.of("MODULES"), calls);
            var module = tree.getPathForRow(1);
            tree.expandPath(module);
            assertEquals(List.of("MODULES", "items-21"), calls);
            assertTrue(tree.getPathForRow(2).getLastPathComponent().toString().contains("denied"));
            tree.collapsePath(module);
            tree.expandPath(module);
            assertEquals(List.of("MODULES", "items-21", "items-21"), calls);
            assertEquals("No items available.", tree.getPathForRow(2).getLastPathComponent().toString());
        });
    }
}
