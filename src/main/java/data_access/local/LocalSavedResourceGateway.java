package data_access.local;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import entity.SavedResource;
import use_case.saved_resources.SaveResult;
import use_case.saved_resources.SavedResourceGateway;

/**
 * JSON-backed local storage for UC4 saved resources.
 *
 * <p>Every operation reloads the file first, so several gateway instances in the
 * same JVM do not overwrite each other. findAll, updateNote, and delete throw
 * IllegalStateException when the file cannot be read or written.
 */
public final class LocalSavedResourceGateway implements SavedResourceGateway {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Object STORAGE_LOCK = new Object();

    private final Path storageFile;
    private final List<SavedResource> resources = new ArrayList<>();
    private String storageError;

    public LocalSavedResourceGateway() {
        this(Path.of(
            System.getProperty("user.home"),
            ".canvas-academic-assistant",
            "saved-resources.json"
        ));
    }

    public LocalSavedResourceGateway(Path storageFile) {
        if (storageFile == null) {
            throw new IllegalArgumentException("Storage file is required.");
        }
        this.storageFile = storageFile.toAbsolutePath().normalize();
        load();
    }

    @Override
    public synchronized SaveResult save(String title, URI sourceUrl, Long courseId, String courseName) {
        synchronized (STORAGE_LOCK) {
            reloadLatest();
            if (storageError != null) {
                return SaveResult.failure(storageError);
            }

            final SavedResource candidate = new SavedResource(
                UUID.randomUUID().toString(), title, sourceUrl, courseId, courseName, "");
            final String candidateKey = sourceKey(candidate.getSourceUrl());

            for (SavedResource existing : resources) {
                if (sourceKey(existing.getSourceUrl()).equals(candidateKey)) {
                    return new SaveResult(existing, true);
                }
            }

            resources.add(candidate);
            try {
                persist();
                return new SaveResult(candidate, false);
            }
            catch (IllegalStateException failure) {
                resources.remove(resources.size() - 1);
                return SaveResult.failure(failure.getMessage());
            }
        }
    }

    @Override
    public synchronized List<SavedResource> findAll() {
        synchronized (STORAGE_LOCK) {
            reloadLatest();
            if (storageError != null) {
                throw new IllegalStateException(storageError);
            }
            return List.copyOf(resources);
        }
    }

    @Override
    public synchronized boolean updateNote(String id, String note) {
        synchronized (STORAGE_LOCK) {
            reloadLatest();
            if (storageError != null) {
                throw new IllegalStateException(storageError);
            }

            for (int index = 0; index < resources.size(); index++) {
                final SavedResource old = resources.get(index);
                if (old.getId().equals(id)) {
                    final SavedResource updated = new SavedResource(old.getId(), old.getTitle(),
                        old.getSourceUrl(), old.getCourseId(), old.getCourseName(), note);
                    resources.set(index, updated);
                    try {
                        persist();
                        return true;
                    }
                    catch (IllegalStateException failure) {
                        resources.set(index, old);
                        throw failure;
                    }
                }
            }
            return false;
        }
    }

    @Override
    public synchronized boolean delete(String id) {
        synchronized (STORAGE_LOCK) {
            reloadLatest();
            if (storageError != null) {
                throw new IllegalStateException(storageError);
            }

            for (int index = 0; index < resources.size(); index++) {
                if (resources.get(index).getId().equals(id)) {
                    final SavedResource removed = resources.remove(index);
                    try {
                        persist();
                        return true;
                    }
                    catch (IllegalStateException failure) {
                        resources.add(index, removed);
                        throw failure;
                    }
                }
            }
            return false;
        }
    }

    /**
     * Allows a diagnostic UI to display a storage problem.
     *
     * @return the current storage error message, or null when storage works
     */
    public synchronized String storageError() {
        return storageError;
    }

    private void reloadLatest() {
        resources.clear();
        storageError = null;
        load();
    }

    private void load() {
        if (!Files.exists(storageFile)) {
            return;
        }

        boolean duplicateFound = false;
        final Set<String> loadedUrls = new HashSet<>();

        try {
            final String content = Files.readString(storageFile, StandardCharsets.UTF_8);
            if (content.isBlank()) {
                return;
            }

            final StoredResource[] stored = JSON.readValue(content, StoredResource[].class);
            if (stored == null) {
                return;
            }

            for (StoredResource item : stored) {
                if (item == null) {
                    throw new IOException("The file contains an empty saved-resource entry.");
                }
                final URI sourceUrl = URI.create(item.sourceUrl);
                if (!loadedUrls.add(sourceKey(sourceUrl))) {
                    duplicateFound = true;
                    continue;
                }
                resources.add(new SavedResource(item.id, item.title, sourceUrl,
                    item.courseId, item.courseName, item.note));
            }
        }
        catch (Exception failure) {
            resources.clear();
            storageError = "Saved resources could not be read. "
                + "The local storage file may be damaged.";
            return;
        }

        // Keep only the first entry for each URL and clean the JSON file.
        if (duplicateFound) {
            try {
                persist();
            }
            catch (IllegalStateException ignored) {
                // Reads still work; the next write retries the cleanup.
                storageError = null;
            }
        }
    }

    private static String sourceKey(URI sourceUrl) {
        return sourceUrl.normalize().toASCIIString();
    }

    private void persist() {
        final Path parent = storageFile.getParent();
        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }

            final List<StoredResource> stored = new ArrayList<>();
            for (SavedResource resource : resources) {
                stored.add(StoredResource.from(resource));
            }
            final String json = JSON.writerWithDefaultPrettyPrinter().writeValueAsString(stored);

            final Path temporary = storageFile.resolveSibling(
                storageFile.getFileName() + ".tmp-" + UUID.randomUUID());
            try {
                Files.writeString(temporary, json, StandardCharsets.UTF_8);
                try {
                    Files.move(temporary, storageFile,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                }
                catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(temporary, storageFile, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            finally {
                Files.deleteIfExists(temporary);
            }
        }
        catch (IOException failure) {
            storageError = "Saved resources could not be written locally.";
            throw new IllegalStateException(storageError, failure);
        }
    }

    /** Jackson DTO. The entity itself remains free of data-access concerns. */
    public static final class StoredResource {
        public String id;
        public String title;
        public String sourceUrl;
        public Long courseId;
        public String courseName;
        public String note;

        public StoredResource() {
        }

        /**
         * Converts a saved resource into its JSON storage form.
         *
         * @param resource the saved resource to convert
         * @return the DTO written to the JSON file
         */
        public static StoredResource from(SavedResource resource) {
            final StoredResource result = new StoredResource();
            result.id = resource.getId();
            result.title = resource.getTitle();
            result.sourceUrl = resource.getSourceUrl().toASCIIString();
            result.courseId = resource.getCourseId();
            result.courseName = resource.getCourseName();
            result.note = resource.getNote();
            return result;
        }
    }
}
