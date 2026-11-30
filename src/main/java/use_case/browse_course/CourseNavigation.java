package use_case.browse_course;

import java.net.URI;
import java.util.List;

public final class CourseNavigation {
    private CourseNavigation() { }

    public enum Section { MODULES, PAGES, FILES }

    public static final class Tab {
        public final String id;
        public final String title;
        public final Section section;
        public final URI source;

        public Tab(String id, String title, Section section, URI source) {
            this.id = id;
            this.title = title;
            this.section = section;
            this.source = source;
        }
    }

    public static final class Entry {
        public final String title;
        public final long moduleId;
        public final int indent;
        public final URI source;
        public final String mediaType;

        public Entry(String title, long moduleId, int indent, URI source) {
            this(title, moduleId, indent, source, "");
        }

        public Entry(String title, long moduleId, int indent, URI source, String mediaType) {
            this.title = title;
            this.moduleId = moduleId;
            this.indent = indent;
            this.source = source;
            this.mediaType = mediaType;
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
