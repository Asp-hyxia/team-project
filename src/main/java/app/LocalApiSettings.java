package app;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

/** Reads per-user credentials and allows environment variables to override individual values. */
final class LocalApiSettings {
    private static final List<String> KEYS = List.of("CANVAS_ORIGIN", "CANVAS_TOKEN", "DEEPSEEK_API_KEY", "DEEPSEEK_MODEL");

    private final Path path;
    private final Map<String, String> environment;
    private final Properties file;

    private LocalApiSettings(Path path, Map<String, String> environment, Properties file) {
        this.path = path;
        this.environment = environment;
        this.file = file;
    }

    static LocalApiSettings load() throws IOException {
        return load(defaultPath(), System.getenv());
    }

    static LocalApiSettings empty() {
        return new LocalApiSettings(defaultPath(), System.getenv(), new Properties());
    }

    private static Path defaultPath() {
        return Path.of(System.getProperty("user.home"), ".canvas-academic-assistant", "settings.properties");
    }

    static LocalApiSettings load(Path path, Map<String, String> environment) throws IOException {
        final Properties file = new Properties();
        try (var reader = Files.newBufferedReader(path)) {
            file.load(reader);
        }
        catch (NoSuchFileException ignored) {
            // A process with environment variables can run without a settings file.
        }
        return new LocalApiSettings(path, environment, file);
    }

    String value(String key) {
        final String override = environment.getOrDefault(key, "");
        return override.isBlank() ? file.getProperty(key, "").strip() : override.strip();
    }

    String require(String key) {
        final String value = value(key);
        if (value.isEmpty()) {
            throw new IllegalArgumentException(key + " is required.");
        }
        return value;
    }

    Map<String, String> formValues() {
        final Map<String, String> values = new LinkedHashMap<>();
        for (String key : KEYS) {
            values.put(key, file.getProperty(key, ""));
        }
        return values;
    }

    Set<String> environmentKeys() {
        return KEYS.stream()
                .filter(key -> !environment.getOrDefault(key, "").isBlank())
                .collect(Collectors.toSet());
    }

    LocalApiSettings withEdits(Map<String, String> edits) {
        final Properties updated = new Properties();
        updated.putAll(file);
        final Set<String> overridden = environmentKeys();
        for (String key : KEYS) {
            if (edits.containsKey(key) && !overridden.contains(key)) {
                updated.setProperty(key, edits.get(key).strip());
            }
        }
        return new LocalApiSettings(path, environment, updated);
    }

    boolean sameConnection(LocalApiSettings other) {
        return KEYS.stream().allMatch(key -> value(key).equals(other.value(key)));
    }

    void save() throws IOException {
        final Path destination = path.toAbsolutePath();
        final Path directory = Files.createDirectories(destination.getParent());
        final Path temporary;
        if (Files.getFileStore(directory).supportsFileAttributeView(PosixFileAttributeView.class)) {
            temporary = Files.createTempFile(directory, ".settings-", ".tmp",
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        }
        else {
            temporary = Files.createTempFile(directory, ".settings-", ".tmp");
        }
        try {
            try (var writer = Files.newBufferedWriter(temporary)) {
                file.store(writer, "Canvas Academic Assistant settings");
            }
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
            catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        finally {
            Files.deleteIfExists(temporary);
        }
    }
}
