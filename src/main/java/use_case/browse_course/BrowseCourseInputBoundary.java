package use_case.browse_course;

import java.net.URI;
import use_case.ask_page.PageContent;
import use_case.find_resources.DiscoveryException;

public interface BrowseCourseInputBoundary {
    CourseBrowseGateway.Home open(String address) throws DiscoveryException;
    PageContent follow(long courseId, URI destination) throws DiscoveryException;
    boolean canPreview(long courseId, URI destination);
}
