package use_case.saved_resources;

import entity.SavedResource;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public interface SavedResourceGateway {
    SaveResult save(String title, URI sourceUrl);

    default SaveResult save(
            String title,
            URI sourceUrl,
            Long courseId,
            String courseName) {
        return save(title, sourceUrl);
    }

    List<SavedResource> findAll();

    default List<SavedResource> findByTitle(String query) {
        String normalized = query == null
                ? ""
                : query.toLowerCase(Locale.ROOT).strip();

        if (normalized.isEmpty()) {
            return findAll();
        }

        List<SavedResource> result = new ArrayList<>();
        for (SavedResource resource : findAll()) {
            if (resource.getTitle()
                    .toLowerCase(Locale.ROOT)
                    .contains(normalized)) {
                result.add(resource);
            }
        }
        return result;
    }

    default boolean updateNote(String id, String note) {
        return false;
    }

    default boolean clearNote(String id) {
        return updateNote(id, "");
    }

    boolean delete(String id);
}