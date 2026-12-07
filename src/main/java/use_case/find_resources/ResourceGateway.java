package use_case.find_resources;

import java.util.List;

import entity.Course;

/** Implementations must enforce current-user course scope and return metadata only. */
public interface ResourceGateway {
    List<Course> listCourses() throws DiscoveryException;

    ResourceListing listResources(long courseId) throws DiscoveryException;
}
