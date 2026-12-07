package data_access.canvas;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;

import use_case.browse_course.RecentCourses;

/** Stores up to ten canonical course links. Credentials stay in the Canvas connection. */
public final class LocalRecentCourses implements RecentCourses {
    private static final int LIMIT = 10;
    private final String key;

    public LocalRecentCourses(URI origin) {
        key = "courses-" + UUID.nameUUIDFromBytes(origin.resolve("/").toASCIIString()
                .getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public List<String> list() {
        try {
            final String value = settings().get(key, "");
            return value.isEmpty() ? List.of() : Arrays.asList(value.split("\\n"));
        }
        catch (SecurityException exception) {
            return List.of();
        }
    }

    @Override
    public void remember(URI course) {
        final List<String> links = new ArrayList<>(list());
        final String address = course.toASCIIString();
        links.remove(address);
        links.add(0, address);
        try {
            settings().put(key, String.join("\n", links.subList(0, Math.min(LIMIT, links.size()))));
        }
        catch (SecurityException | IllegalArgumentException exception) {
            // Browsing works even if local preferences cannot be written.
        }
    }

    private Preferences settings() {
        return Preferences.userNodeForPackage(LocalRecentCourses.class);
    }
}
