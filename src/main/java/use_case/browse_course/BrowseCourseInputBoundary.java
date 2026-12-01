package use_case.browse_course;

import java.net.URI;
import java.util.List;
import use_case.ask_page.PageContent;
import use_case.find_resources.DiscoveryException;

public interface BrowseCourseInputBoundary {
    CourseBrowseGateway.Home open(String address) throws DiscoveryException;
    PageContent follow(long courseId, URI destination) throws DiscoveryException;
    boolean canPreview(long courseId, URI destination);
    boolean isModulesLink(long courseId, URI destination);
    List<String> recentCourses();
    CourseNavigation.Listing listSection(long courseId, CourseNavigation.Section section) throws DiscoveryException;
    CourseNavigation.Listing listModuleItems(long courseId, long moduleId) throws DiscoveryException;
}
