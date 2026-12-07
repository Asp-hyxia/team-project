package app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;

/** Reads per-user credentials and allows environment variables to override individual values. */
final class LocalApiSettings {
    private final Map<String, String> environment;
    private final Properties file;

    private LocalApiSettings(Map<String, String> environment, Properties file) {
        this.environment = environment;
        this.file = file;
    }

    static LocalApiSettings load() throws IOException {
        final Path path = Path.of(System.getProperty("user.home"), ".canvas-academic-assistant", "settings.properties");
        return load(path, System.getenv());
    }

    static LocalApiSettings load(Path path, Map<String, String> environment) throws IOException {
        final Properties file = new Properties();
        try (var reader = Files.newBufferedReader(path)) {
            file.load(reader);
        }
        catch (NoSuchFileException ignored) {
            // A process with environment variables can run without a settings file.
        }
        return new LocalApiSettings(environment, file);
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
}
