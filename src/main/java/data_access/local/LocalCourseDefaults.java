package data_access.local;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongFunction;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import use_case.ask_page.PageContent;
import use_case.question_answering.CourseQuestionInputBoundary;

/** Read-only local configuration keyed by canonical Canvas course URL. */
public final class LocalCourseDefaults implements LongFunction<List<String>> {
    public static final String FILE_NAME = "uc2-default-references.json";
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private final URI origin;
    private final Map<URI, List<String>> references;

    public LocalCourseDefaults(URI origin) throws IOException {
        this(Path.of(System.getProperty("user.home"), ".canvas-academic-assistant", FILE_NAME), origin);
    }

    public LocalCourseDefaults(Path file, URI origin) throws IOException {
        this.origin = origin;
        references = read(file);
    }

    @Override
    public List<String> apply(long courseId) {
        return references.getOrDefault(origin.resolve("/courses/" + courseId), List.of());
    }

    private static Map<URI, List<String>> read(Path file) throws IOException {
        final JsonNode configuration;
        try (var reader = Files.newBufferedReader(file)) {
            configuration = JSON.readTree(reader);
        }
        catch (NoSuchFileException exception) {
            return Map.of();
        }
        if (configuration == null || !configuration.isObject()) {
            throw new IOException("Course defaults must be a JSON object.");
        }
        final Map<URI, List<String>> courses = new HashMap<>();
        final var entries = configuration.fields();
        while (entries.hasNext()) {
            final var entry = entries.next();
            if (courses.putIfAbsent(courseUrl(entry.getKey()), referenceIds(entry.getValue())) != null) {
                throw new IOException("Configure each course URL only once.");
            }
        }
        return Map.copyOf(courses);
    }

    private static URI courseUrl(String value) throws IOException {
        final URI url;
        try {
            url = URI.create(value);
        }
        catch (IllegalArgumentException exception) {
            throw new IOException("Invalid course URL.", exception);
        }
        if (!"https".equalsIgnoreCase(url.getScheme()) || url.getHost() == null || url.getUserInfo() != null
                || url.getRawQuery() != null || url.getRawFragment() != null
                || !url.getRawPath().matches("/courses/[1-9][0-9]*")) {
            throw new IOException("Use a canonical HTTPS Canvas course URL.");
        }
        return url;
    }

    private static List<String> referenceIds(JsonNode entries) throws IOException {
        if (!entries.isArray()) {
            throw new IOException("Each course needs an array of reference IDs.");
        }
        final Set<String> ids = new LinkedHashSet<>();
        for (JsonNode entry : entries) {
            final String id = entry.isTextual() ? entry.textValue().strip() : "";
            if (!id.matches("file/[1-9][0-9]*") && (!PageContent.isValidSlug(id) || id.contains("%"))) {
                throw new IOException("A reference must be a Page slug or a PDF file ID in file/123 format.");
            }
            ids.add(id);
        }
        if (ids.size() > CourseQuestionInputBoundary.MAX_REFERENCES) {
            throw new IOException("Use at most three default references per course.");
        }
        return List.copyOf(ids);
    }
}
