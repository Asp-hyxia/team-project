package use_case.saved_resources;

import java.net.URI;

public final class SaveResourceInputData {
    private final String title;
    private final URI sourceUrl;
    private final Long courseId;
    private final String courseName;

    public SaveResourceInputData(String title, URI sourceUrl) {
        this(title, sourceUrl, null, "");
    }

    public SaveResourceInputData(
            String title,
            URI sourceUrl,
            Long courseId,
            String courseName) {
        this.title = title;
        this.sourceUrl = sourceUrl;
        this.courseId = courseId;
        this.courseName = courseName;
    }

    public String getTitle() {
        return title;
    }

    public URI getSourceUrl() {
        return sourceUrl;
    }

    public Long getCourseId() {
        return courseId;
    }

    public String getCourseName() {
        return courseName;
    }
}