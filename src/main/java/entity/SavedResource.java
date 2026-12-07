package entity;

import java.net.URI;
import java.util.Objects;

/**
 * A Canvas resource the user saved, with its course and an optional note.
 */
public final class SavedResource {
    public static final String UNKNOWN_COURSE = "Unknown course";

    private final String id;
    private final String title;
    private final URI sourceUrl;
    private final Long courseId;
    private final String courseName;
    private final String note;

    /**
     * Creates a saved resource without course metadata, for backwards compatibility.
     *
     * @param id the saved resource ID
     * @param title the resource title
     * @param sourceUrl the canonical HTTPS URL of the resource
     */
    public SavedResource(String id, String title, URI sourceUrl) {
        this(id, title, sourceUrl, null, UNKNOWN_COURSE, "");
    }

    public SavedResource(String id, String title, URI sourceUrl, Long courseId, String courseName, String note) {
        requireIdAndTitle(id, title);
        requireCanonicalHttps(sourceUrl);
        requirePositiveCourseId(courseId);
        this.id = id;
        this.title = title;
        this.sourceUrl = sourceUrl;
        this.courseId = courseId;
        this.courseName = normalizeCourseName(courseName);
        this.note = Objects.requireNonNullElse(note, "");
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

    private static void requireIdAndTitle(String candidateId, String candidateTitle) {
        if (Objects.requireNonNull(candidateId).isBlank() || Objects.requireNonNull(candidateTitle).isBlank()) {
            throw new IllegalArgumentException("Saved resource needs an ID and title.");
        }
    }

    private static void requireCanonicalHttps(URI url) {
        Objects.requireNonNull(url);
        if (!"https".equals(url.getScheme())
            || url.getHost() == null
            || url.getUserInfo() != null
            || url.getQuery() != null
            || url.getFragment() != null) {
            throw new IllegalArgumentException("Source must be a canonical HTTPS URL.");
        }
    }

    private static void requirePositiveCourseId(Long candidateCourseId) {
        if (candidateCourseId != null && candidateCourseId <= 0) {
            throw new IllegalArgumentException("Course ID must be positive.");
        }
    }

    private static String normalizeCourseName(String value) {
        String result = UNKNOWN_COURSE;
        if (value != null && !value.isBlank()) {
            result = value;
        }
        return result;
    }
}
