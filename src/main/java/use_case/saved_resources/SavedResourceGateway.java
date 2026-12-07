package use_case.saved_resources;

import java.net.URI;
import java.util.List;

import entity.SavedResource;

/**
 * Local storage for UC4 saved resources.
 * Save reports storage failures through SaveResult; the other methods throw
 * IllegalStateException when local storage cannot be read or written.
 */
public interface SavedResourceGateway {
    /**
     * Saves a new resource, or returns the existing one with the same source URL.
     *
     * @param title the resource title
     * @param sourceUrl the canonical HTTPS URL of the resource
     * @param courseId the Canvas course ID, or null if unknown
     * @param courseName the course name shown to the user
     * @return the outcome of the save
     */
    SaveResult save(String title, URI sourceUrl, Long courseId, String courseName);

    /**
     * Returns every saved resource.
     *
     * @return all saved resources
     */
    List<SavedResource> findAll();

    /**
     * Replaces the note of a saved resource.
     *
     * @param id the saved resource ID
     * @param note the new note text
     * @return false if no saved resource has this ID
     */
    boolean updateNote(String id, String note);

    /**
     * Deletes a saved resource.
     *
     * @param id the saved resource ID
     * @return false if no saved resource has this ID
     */
    boolean delete(String id);
}
