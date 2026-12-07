package use_case.saved_resources;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import entity.SavedResource;

final class InMemorySavedResourceGateway implements SavedResourceGateway {
    final List<SavedResource> resources = new ArrayList<>();
    RuntimeException failure;
    URI lastSavedUrl;

    SavedResource add(String id, String title, String courseName) {
        final SavedResource resource = new SavedResource(id, title,
                URI.create("https://q.utoronto.ca/courses/1/pages/" + id), 1L, courseName, "");
        resources.add(resource);
        return resource;
    }

    @Override public SaveResult save(String title, URI sourceUrl, Long courseId, String courseName) {
        if (failure != null) {
            throw failure;
        }
        lastSavedUrl = sourceUrl;
        final SavedResource resource = new SavedResource("new", title, sourceUrl, courseId, courseName, "");
        resources.add(resource);
        return new SaveResult(resource, false);
    }

    @Override public List<SavedResource> findAll() {
        if (failure != null) {
            throw failure;
        }
        return List.copyOf(resources);
    }

    @Override public boolean updateNote(String id, String note) {
        if (failure != null) {
            throw failure;
        }
        for (int i = 0; i < resources.size(); i++) {
            final SavedResource old = resources.get(i);
            if (old.getId().equals(id)) {
                resources.set(i, new SavedResource(id, old.getTitle(), old.getSourceUrl(),
                        old.getCourseId(), old.getCourseName(), note));
                return true;
            }
        }
        return false;
    }

    @Override public boolean delete(String id) {
        if (failure != null) {
            throw failure;
        }
        return resources.removeIf(resource -> resource.getId().equals(id));
    }
}
