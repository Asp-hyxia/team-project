package interface_adapter.saved_resources;

import java.net.URI;

public final class SavedResourceViewData {
    private final String id;
    private final String title;
    private final URI sourceUrl;
    private final String courseName;
    private final String note;

    public SavedResourceViewData(
        String id,
        String title,
        URI sourceUrl,
        String courseName,
        String note) {
        this.id = id;
        this.title = title;
        this.sourceUrl = sourceUrl;
        this.courseName = courseName;
        this.note = note;
    }

    /**
     * Returns a copy of this resource with a different note.
     *
     * @param newNote the replacement note text
     * @return a new view data object with the same fields except the note
     */
    public SavedResourceViewData withNote(String newNote) {
        return new SavedResourceViewData(id, title, sourceUrl, courseName, newNote);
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
