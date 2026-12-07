package architecture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** Checks declared imports across every production source, including future teammates' code. */
class DependencyRuleTest {
    @Test void importsPointInward() throws Exception {
        final Map<String, Set<String>> allowed = Map.of(
                "entity", Set.of("java"),
                "use_case", Set.of("java", "entity", "use_case"),
                "interface_adapter", Set.of("java", "use_case", "interface_adapter"),
                "view", Set.of("java", "javax", "org", "interface_adapter"),
                "data_access", Set.of("java", "com", "org", "entity", "use_case", "data_access"),
                "infrastructure", Set.of("java", "com", "entity", "use_case", "infrastructure"));
        final Pattern imports = Pattern.compile("(?m)^import (?:static )?([a-zA-Z_][\\w]*)\\.");
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : (Iterable<Path>) files.filter(path -> path.toString().endsWith(".java"))::iterator) {
                final String layer = Path.of("src/main/java").relativize(file).getName(0).toString();
                if ("app".equals(layer)) {
                    continue;
                }
                assertTrue(allowed.containsKey(layer), "Unknown layer: " + file);
                final Matcher matcher = imports.matcher(Files.readString(file));
                while (matcher.find()) {
                    assertTrue(
                            allowed.get(layer).contains(matcher.group(1)),
                            "Outward dependency: " + file + " -> " + matcher.group());
                }
            }
        }
    }

    /** UC5 keeps entities and Jsoup out of its View and interface adapters. */
    @Test void uc5ViewAndAdaptersDoNotImportEntitiesOrJsoup() throws Exception {
        final List<Path> files = uc5Files();
        for (Path file : files) {
            final String source = Files.readString(file);
            assertFalse(source.matches("(?m)^import entity\\..*$"), "UC5 must not import an entity: " + file);
            assertFalse(source.contains("import org.jsoup"), "UC5 must not import Jsoup: " + file);
        }
    }

    /** UC5 use cases reach HTML through their own text-extraction port, not Jsoup directly. */
    @Test void uc5UseCasesDoNotImportJsoup() throws Exception {
        final List<Path> files = new ArrayList<>();
        for (String directory : List.of("src/main/java/use_case/announcements",
                "src/main/java/use_case/summarize_announcements")) {
            try (Stream<Path> stream = Files.walk(Path.of(directory))) {
                stream.filter(path -> path.toString().endsWith(".java")).forEach(files::add);
            }
        }
        for (Path file : files) {
            assertFalse(Files.readString(file).contains("import org.jsoup"),
                    "UC5 use case must not import Jsoup: " + file);
        }
    }

    private static List<Path> uc5Files() throws Exception {
        final List<Path> files = new ArrayList<>();
        files.add(Path.of("src/main/java/view/AnnouncementsView.java"));
        for (String directory : List.of("src/main/java/interface_adapter/announcements", "src/main/java/interface_adapter/import_tasks",
                "src/main/java/interface_adapter/summarize_announcements")) {
            try (Stream<Path> stream = Files.walk(Path.of(directory))) {
                stream.filter(path -> path.toString().endsWith(".java")).forEach(files::add);
            }
        }
        return files;
    }
}
