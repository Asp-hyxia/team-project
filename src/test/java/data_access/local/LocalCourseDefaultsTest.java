package data_access.local;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LocalCourseDefaultsTest {
    private static final URI ORIGIN = URI.create("https://canvas.example.edu");

    @TempDir
    Path temporary;

    @Test
    void usesOnlyTheSelectedOriginAndCourseAndDeduplicatesIds() throws IOException {
        final Path configuration = temporary.resolve(LocalCourseDefaults.FILE_NAME);
        Files.writeString(configuration, "{"
                + "\"https://canvas.example.edu/courses/42\":[\"syllabus\",\"file/123\",\"syllabus\"],"
                + "\"https://canvas.example.edu/courses/43\":[\"overview\"],"
                + "\"https://other.example.edu/courses/42\":[\"other-syllabus\"]}");

        final var defaults = new LocalCourseDefaults(configuration, ORIGIN);
        assertEquals(List.of("syllabus", "file/123"), defaults.apply(42));
        assertEquals(List.of("overview"), defaults.apply(43));
        assertTrue(defaults.apply(44).isEmpty());
    }

    @Test
    void missingConfigurationLeavesCoursesWithoutDefaults() throws IOException {
        assertTrue(new LocalCourseDefaults(temporary.resolve(LocalCourseDefaults.FILE_NAME), ORIGIN)
                .apply(42).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "{", "{\"https://canvas.example.edu/courses/42\":\"syllabus\"}",
            "{\"https://canvas.example.edu/courses/42\":[\"a\",\"b\",\"c\",\"d\"]}",
            "{\"https://canvas.example.edu/courses/42\":[\"file/0\"]}",
            "{\"https://canvas.example.edu/courses/42\":[42]}"})
    void reportsInvalidConfiguration(String json) throws IOException {
        final Path configuration = temporary.resolve(LocalCourseDefaults.FILE_NAME);
        Files.writeString(configuration, json);
        assertThrows(IOException.class, () -> new LocalCourseDefaults(configuration, ORIGIN));
    }
}
