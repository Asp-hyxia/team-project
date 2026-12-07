package use_case.saved_resources;

import java.net.URI;

/**
 * A plain-data snapshot of a saved resource, so outer layers never depend on the entity.
 */
public final class SavedResourceItem {
    private final String id;
    private final String title;
    private final URI sourceUrl;
    private final String courseName;
    private final String note;

    public SavedResourceItem(String id, String title, URI sourceUrl, String courseName, String note) {
        this.id = id;
        this.title = title;
        this.sourceUrl = sourceUrl;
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

    public String getCourseName() {
        return courseName;
    }

    public String getNote() {
        return note;
    }
}
