package app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class LocalApiSettingsTest {
    @TempDir
    Path home;

    @Test
    void readsTheFileAndOverridesIndividualValues() throws IOException {
        final Path path = home.resolve("settings.properties");
        Files.writeString(path, "CANVAS_ORIGIN=https://canvas.example.edu\n"
                + "CANVAS_TOKEN=example-canvas-token\nDEEPSEEK_API_KEY=example-model-key\n");

        final LocalApiSettings settings = LocalApiSettings.load(path,
                Map.of("CANVAS_TOKEN", "  environment-token  ", "DEEPSEEK_API_KEY", " "));

        assertEquals("https://canvas.example.edu", settings.require("CANVAS_ORIGIN"));
        assertEquals("environment-token", settings.require("CANVAS_TOKEN"));
        assertEquals("example-model-key", settings.value("DEEPSEEK_API_KEY"));
        assertEquals("", settings.value("DEEPSEEK_MODEL"));
    }

    @Test
    void supportsAnEnvironmentOnlySetupAndIdentifiesMissingKeys() throws IOException {
        final LocalApiSettings settings = LocalApiSettings.load(home.resolve("settings.properties"),
                Map.of("CANVAS_TOKEN", "example-canvas-token"));

        assertEquals("example-canvas-token", settings.require("CANVAS_TOKEN"));
        final var error = assertThrows(IllegalArgumentException.class, () -> settings.require("CANVAS_ORIGIN"));
        assertEquals("CANVAS_ORIGIN is required.", error.getMessage());
    }
}
