package use_case.browse_course;

import java.net.URI;
import java.util.List;

/** Defines storage operations for recent Canvas course URLs. */
public interface RecentCourses {
    /**
     * Returns recent course URLs in display order.
     *
     * @return recent course URLs
     */
    List<String> list();

    /**
     * Records the course as recently opened.
     *
     * @param course canonical URL of the opened course
     */
    void remember(URI course);
}
