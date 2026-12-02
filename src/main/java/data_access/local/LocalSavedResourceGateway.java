package data_access.local;

import com.fasterxml.jackson.databind.ObjectMapper;
import entity.SavedResource;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import use_case.saved_resources.SaveResult;
import use_case.saved_resources.SavedResourceGateway;
import java.util.HashSet;
import java.util.Set;

/**
 * JSON-backed local storage for UC4 saved resources.
 *
 * The default constructor stores data under the user's home directory.
 * Tests can inject a temporary file through the Path constructor.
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
    public synchronized SaveResult save(String title, URI sourceUrl) {
        return save(title, sourceUrl, null, SavedResource.UNKNOWN_COURSE);
    }

    @Override
    public synchronized SaveResult save(
            String title,
            URI sourceUrl,
            Long courseId,
            String courseName) {

        synchronized (STORAGE_LOCK) {
            reloadLatest();

            if (storageError != null) {
                return SaveResult.failure(storageError);
            }

            SavedResource candidate = new SavedResource(
                    UUID.randomUUID().toString(),
                    title,
                    sourceUrl,
                    courseId,
                    courseName,
                    ""
            );

            String candidateKey = sourceKey(candidate.getSourceUrl());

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
        return List.copyOf(resources);
    }

    @Override
    public synchronized List<SavedResource> findByTitle(String query) {
        String normalized = query == null
                ? ""
                : query.toLowerCase(Locale.ROOT).strip();

        if (normalized.isEmpty()) {
            return findAll();
        }

        List<SavedResource> result = new ArrayList<>();
        for (SavedResource resource : resources) {
            if (resource.getTitle()
                    .toLowerCase(Locale.ROOT)
                    .contains(normalized)) {
                result.add(resource);
            }
        }
        return List.copyOf(result);
    }

    @Override
    public synchronized boolean updateNote(String id, String note) {
        synchronized (STORAGE_LOCK) {
            reloadLatest();

            if (storageError != null) {
                return false;
            }

            for (int index = 0; index < resources.size(); index++) {
                SavedResource old = resources.get(index);

                if (old.getId().equals(id)) {
                    SavedResource updated = new SavedResource(
                            old.getId(),
                            old.getTitle(),
                            old.getSourceUrl(),
                            old.getCourseId(),
                            old.getCourseName(),
                            note
                    );

                    resources.set(index, updated);

                    try {
                        persist();
                        return true;
                    }
                    catch (IllegalStateException failure) {
                        resources.set(index, old);
                        return false;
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
                return false;
            }

            for (int index = 0; index < resources.size(); index++) {
                if (resources.get(index).getId().equals(id)) {
                    SavedResource removed = resources.remove(index);

                    try {
                        persist();
                        return true;
                    }
                    catch (IllegalStateException failure) {
                        resources.add(index, removed);
                        return false;
                    }
                }
            }

            return false;
        }
    }

    /**
     * Allows a Presenter or diagnostic UI to display a storage problem.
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
        Set<String> loadedUrls = new HashSet<>();

        try {
            String content = Files.readString(
                    storageFile,
                    StandardCharsets.UTF_8
            );

            if (content.isBlank()) {
                return;
            }

            StoredResource[] stored =
                    JSON.readValue(content, StoredResource[].class);

            if (stored == null) {
                return;
            }

            for (StoredResource item : stored) {
                if (item == null) {
                    throw new IOException(
                            "The file contains an empty saved-resource entry."
                    );
                }

                URI sourceUrl = URI.create(item.sourceUrl);
                String sourceKey = sourceKey(sourceUrl);

                if (!loadedUrls.add(sourceKey)) {
                    duplicateFound = true;
                    continue;
                }

                resources.add(new SavedResource(
                        item.id,
                        item.title,
                        sourceUrl,
                        item.courseId,
                        item.courseName,
                        item.note
                ));
            }
        }
        catch (Exception failure) {
            resources.clear();
            storageError =
                    "Saved resources could not be read. "
                            + "The local storage file may be damaged.";
            return;
        }

        /*
         * Keep only the first entry for each URL and clean the JSON file.
         * If rewriting fails, the deduplicated in-memory list is still kept.
         */
        if (duplicateFound) {
            try {
                persist();
            }
            catch (IllegalStateException ignored) {
                // storageError is already set by persist().
            }
        }
    }

    private static String sourceKey(URI sourceUrl) {
        return sourceUrl.normalize().toASCIIString();
    }

    private void persist() {
        Path parent = storageFile.getParent();

        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }

            List<StoredResource> stored = new ArrayList<>();
            for (SavedResource resource : resources) {
                stored.add(StoredResource.from(resource));
            }

            String json = JSON.writerWithDefaultPrettyPrinter()
                    .writeValueAsString(stored);

            Path temporary = storageFile.resolveSibling(
                    storageFile.getFileName() + ".tmp-" + UUID.randomUUID()
            );

            try {
                Files.writeString(
                        temporary,
                        json,
                        StandardCharsets.UTF_8
                );

                try {
                    Files.move(
                            temporary,
                            storageFile,
                            StandardCopyOption.ATOMIC_MOVE,
                            StandardCopyOption.REPLACE_EXISTING
                    );
                }
                catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(
                            temporary,
                            storageFile,
                            StandardCopyOption.REPLACE_EXISTING
                    );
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

    /**
     * Jackson DTO. The entity itself remains free of data-access concerns.
     */
    public static final class StoredResource {
        public String id;
        public String title;
        public String sourceUrl;
        public Long courseId;
        public String courseName;
        public String note;

        public StoredResource() {
        }

        public static StoredResource from(SavedResource resource) {
            StoredResource result = new StoredResource();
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