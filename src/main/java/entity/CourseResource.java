package entity;

import java.net.URI;
import java.util.List;
import java.util.Objects;

/** Metadata only. A source URL is a Canvas page, never a signed download URL. */
public final class CourseResource {
    public enum Type { PAGE, FILE, MODULE_ITEM }

    private final String id;
    private final long courseId;
    private final String title;
    private final Type type;
    private final URI sourceUrl;
    private final List<String> locations;
    private final String mediaType;

    public CourseResource(String id, long courseId, String title, Type type, URI sourceUrl) {
        this(id, courseId, title, type, sourceUrl, List.of());
    }

    public CourseResource(String id, long courseId, String title, Type type, URI sourceUrl, List<String> locations) {
        this(id, courseId, title, type, sourceUrl, locations, "");
    }

    public CourseResource(String id, long courseId, String title, Type type, URI sourceUrl,
                          List<String> locations, String mediaType) {
        if (Objects.requireNonNull(id).isBlank() || courseId <= 0
                || Objects.requireNonNull(title).isBlank()) {
            throw new IllegalArgumentException("Resource needs an ID, course and title.");
        }
        this.sourceUrl = Objects.requireNonNull(sourceUrl);
        if (!"https".equals(sourceUrl.getScheme()) || sourceUrl.getHost() == null
                || sourceUrl.getUserInfo() != null || sourceUrl.getQuery() != null
                || sourceUrl.getFragment() != null) {
            throw new IllegalArgumentException("Source must be a canonical HTTPS URL.");
        }
        this.id = id;
        this.courseId = courseId;
        this.title = title;
        this.type = Objects.requireNonNull(type);
        this.locations = List.copyOf(locations);
        this.mediaType = Objects.requireNonNull(mediaType);
    }

    public String getId() {
        return id;
    }

    public long getCourseId() {
        return courseId;
    }

    public String getTitle() {
        return title;
    }

    public Type getType() {
        return type;
    }

    public URI getSourceUrl() {
        return sourceUrl;
    }

    public List<String> getLocations() {
        return locations;
    }

    public String getMediaType() {
        return mediaType;
    }
}
