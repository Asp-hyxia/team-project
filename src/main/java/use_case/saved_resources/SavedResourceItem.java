package use_case.saved_resources;

import java.net.URI;

/**
 * A plain-data snapshot of a saved resource, so outer layers never depend on the entity.
 */
public final class SavedResourceItem {
    private final String id;
    private final String title;
    private final URI sourceUrl;
    private final Long courseId;
    private final String courseName;
    private final String note;

    /** For resources saved without a course ID. */
    public SavedResourceItem(String id, String title, URI sourceUrl, String courseName, String note) {
        this(id, title, sourceUrl, null, courseName, note);
    }

    public SavedResourceItem(String id, String title, URI sourceUrl, Long courseId,
                             String courseName, String note) {
        this.id = id;
        this.title = title;
        this.sourceUrl = sourceUrl;
        this.courseId = courseId;
        this.courseName = courseName;
        this.note = note;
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
    /** The Canvas course ID, or null when it is unknown. */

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
