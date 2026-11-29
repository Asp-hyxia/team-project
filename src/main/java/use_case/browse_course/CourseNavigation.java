package use_case.browse_course;

import java.net.URI;
import java.util.List;

public final class CourseNavigation {
    private CourseNavigation() { }

    public enum Section { MODULES, PAGES, FILES }

    public static final class Entry {
        public final String title;
        public final long moduleId;
        public final int indent;
        public final URI source;

        public Entry(String title, long moduleId, int indent, URI source) {
            this.title = title;
            this.moduleId = moduleId;
            this.indent = indent;
            this.source = source;
        }
    }

    public static final class Listing {
        public final List<Entry> entries;
        public final List<String> warnings;

        public Listing(List<Entry> entries, List<String> warnings) {
            this.entries = List.copyOf(entries);
            this.warnings = List.copyOf(warnings);
        }
    }
}
