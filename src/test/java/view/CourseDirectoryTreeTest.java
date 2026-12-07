package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import interface_adapter.browse_course.BrowseCourseController;
import interface_adapter.browse_course.BrowseCoursePresenter;
import interface_adapter.browse_course.BrowseCourseViewModel;
import use_case.ask_page.PageContent;
import use_case.browse_course.BrowseCourseInteractor;
import use_case.browse_course.CourseBrowseGateway;
import use_case.browse_course.CourseNavigation;
import use_case.find_resources.DiscoveryException;

class CourseDirectoryTreeTest {
    @Test void moduleItemsLoadOnExpansionAndRetryOnlyWhenReopened() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final List<String> calls = new ArrayList<>();
            final CourseBrowseGateway gateway = new CourseBrowseGateway() {
                @Override public Home readHome(long id) {
                    throw new AssertionError();
                }
                @Override public PageContent readCoursePage(long id, String slug) {
                    throw new AssertionError();
                }
                @Override public CourseNavigation.Listing listSection(long courseId, CourseNavigation.Section section) {
                    calls.add(section.name());
                    return new CourseNavigation.Listing(
                            List.of(new CourseNavigation.Entry("Start Here", 21, 0, null)), List.of());
                }

                @Override public CourseNavigation.Listing listModuleItems(long courseId, long moduleId)
                        throws DiscoveryException {
                    calls.add("items-" + moduleId);
                    if (calls.size() == 2) {
                        throw new DiscoveryException(DiscoveryException.Code.PERMISSION_DENIED);
                    }
                    return new CourseNavigation.Listing(List.of(), List.of());
                }
            };
            final BrowseCourseController controller = new BrowseCourseController(
                    new BrowseCourseInteractor(gateway, URI.create("https://canvas.example")),
                    new BrowseCoursePresenter(new BrowseCourseViewModel()), Runnable::run, Runnable::run);
            final CourseDirectoryTree tree = new CourseDirectoryTree(controller, url -> { });
            tree.showCourse(1, true, List.of(), "");
            assertEquals(List.of("MODULES"), calls);
            final var module = tree.getPathForRow(1);
            tree.expandPath(module);
            assertEquals(List.of("MODULES", "items-21"), calls);
            assertTrue(tree.getPathForRow(2).getLastPathComponent().toString().contains("denied"));
            tree.collapsePath(module);
            tree.expandPath(module);
            assertEquals(List.of("MODULES", "items-21", "items-21"), calls);
            assertEquals("No items available.", tree.getPathForRow(2).getLastPathComponent().toString());
        });
    }

    @Test void rightClickSelectsAResourceWithoutOpeningIt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final URI lecture = URI.create("https://canvas.example/courses/1/pages/lecture");
            final CourseBrowseGateway gateway = new CourseBrowseGateway() {
                @Override public Home readHome(long id) {
                    throw new AssertionError();
                }
                @Override public PageContent readCoursePage(long id, String slug) {
                    throw new AssertionError();
                }
                @Override public CourseNavigation.Listing listSection(long courseId, CourseNavigation.Section section) {
                    return new CourseNavigation.Listing(
                            List.of(new CourseNavigation.Entry("Lecture notes", 0, 0, lecture)), List.of());
                }

                @Override public CourseNavigation.Listing listModuleItems(long courseId, long moduleId) {
                    throw new AssertionError();
                }
            };
            final BrowseCourseController controller = new BrowseCourseController(
                    new BrowseCourseInteractor(gateway, URI.create("https://canvas.example")),
                    new BrowseCoursePresenter(new BrowseCourseViewModel()), Runnable::run, Runnable::run);
            final List<URI> opened = new ArrayList<>();
            final CourseDirectoryTree tree = new CourseDirectoryTree(controller, opened::add);
            tree.setSize(400, 300);
            tree.showCourse(1, true, List.of(), "");
            assertEquals("Lecture notes", tree.getPathForRow(1).getLastPathComponent().toString());

            final var bounds = tree.getRowBounds(1);
            final int x = bounds.x + 2;
            final int y = bounds.y + bounds.height / 2;
            tree.dispatchEvent(new MouseEvent(tree, MouseEvent.MOUSE_PRESSED, 0,
                    InputEvent.BUTTON3_DOWN_MASK, x, y, 1, true, MouseEvent.BUTTON3));
            tree.dispatchEvent(new MouseEvent(tree, MouseEvent.MOUSE_RELEASED, 0, 0, x, y, 1, true,
                    MouseEvent.BUTTON3));
            tree.dispatchEvent(new MouseEvent(tree, MouseEvent.MOUSE_CLICKED, 0, 0, x, y, 1, false,
                    MouseEvent.BUTTON3));

            assertNotNull(tree.selectedResource());
            assertEquals(lecture, tree.selectedResource().source);
            assertTrue(opened.isEmpty());
        });
    }
}
