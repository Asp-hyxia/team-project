package use_case.saved_resources;

import entity.SavedResource;
import java.net.URI;
import java.util.List;

/**
 * Local storage for UC4 saved resources.
 * save reports storage failures through SaveResult; the other methods throw
 * IllegalStateException when local storage cannot be read or written.
 */
public interface SavedResourceGateway {
    /** Saves a new resource, or returns the existing one with the same source URL. */
    SaveResult save(String title, URI sourceUrl, Long courseId, String courseName);

    List<SavedResource> findAll();

    /** @return false if no saved resource has this ID */
    boolean updateNote(String id, String note);

    /** @return false if no saved resource has this ID */
    boolean delete(String id);
}