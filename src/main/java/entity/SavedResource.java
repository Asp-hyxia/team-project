package entity;

import java.net.URI;
import java.util.Objects;

public final class SavedResource {
    public static final String UNKNOWN_COURSE = "Unknown course";

    private final String id;
    private final String title;
    private final URI sourceUrl;
    private final Long courseId;
    private final String courseName;
    private final String note;

    /**
     * Backwards-compatible constructor for resources without course metadata.
     */
    public SavedResource(String id, String title, URI sourceUrl) {
        this(id, title, sourceUrl, null, UNKNOWN_COURSE, "");
    }

    public SavedResource(
            String id,
            String title,
            URI sourceUrl,
            Long courseId,
            String courseName,
            String note) {

        if (Objects.requireNonNull(id).isBlank()
                || Objects.requireNonNull(title).isBlank()) {
            throw new IllegalArgumentException("Saved resource needs an ID and title.");
        }

        Objects.requireNonNull(sourceUrl);

        if (!"https".equals(sourceUrl.getScheme())
                || sourceUrl.getHost() == null
                || sourceUrl.getUserInfo() != null
                || sourceUrl.getQuery() != null
                || sourceUrl.getFragment() != null) {
            throw new IllegalArgumentException("Source must be a canonical HTTPS URL.");
        }

        if (courseId != null && courseId <= 0) {
            throw new IllegalArgumentException("Course ID must be positive.");
        }

        this.id = id;
        this.title = title;
        this.sourceUrl = sourceUrl;
        this.courseId = courseId;
        this.courseName = normalizeCourseName(courseName);
        this.note = note == null ? "" : note;
    }

    private static String normalizeCourseName(String value) {
        if (value == null || value.isBlank()) {
            return UNKNOWN_COURSE;
        }
        return value;
    }

    public String getId() {
        return id;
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

    public String getNote() {
        return note;
    }
}