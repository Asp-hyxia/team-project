package use_case.browse_course;

import java.net.URI;
import java.util.List;

public interface RecentCourses {
    List<String> list();
    void remember(URI course);
}
