package use_case.browse_course;

import java.net.URI;
import java.util.List;

/** Defines the entries and sections used to navigate a Canvas course. */
public final class CourseNavigation {
    private CourseNavigation() {
    }

    /** Identifies the directory sections supported by the browser. */
    public enum Section {
        MODULES,
        PAGES,
        FILES
    }

    /** Describes one navigation link or expandable section. */
    public static final class Tab {
        public final String id;
        public final String title;
        public final Section section;
        public final URI source;

        /**
         * Creates a tab with a Canvas destination and optional expandable section.
         *
         * @param id Canvas identifier for the tab
         * @param title label displayed to the student
         * @param section course directory section
         * @param source original Canvas URL
         */
        public Tab(String id, String title, Section section, URI source) {
            this.id = id;
            this.title = title;
            this.section = section;
            this.source = source;
        }
    }

    /** Describes a resource row or expandable module. */
    public static final class Entry {
        public final String title;
        public final long moduleId;
        public final int indent;
        public final URI source;
        public final String mediaType;

        /**
         * Creates an entry without media type metadata.
         *
         * @param title label displayed to the student
         * @param moduleId Canvas module ID
         * @param indent module item nesting level
         * @param source original Canvas URL
         */
        public Entry(String title, long moduleId, int indent, URI source) {
            this(title, moduleId, indent, source, "");
        }

        /**
         * Creates an entry with its destination and media type metadata.
         *
         * @param title label displayed to the student
         * @param moduleId Canvas module ID
         * @param indent module item nesting level
         * @param source original Canvas URL
         * @param mediaType file type, or empty when unknown
         */
        public Entry(String title, long moduleId, int indent, URI source, String mediaType) {
            this.title = title;
            this.moduleId = moduleId;
            this.indent = indent;
            this.source = source;
            this.mediaType = mediaType;
        }
    }

    /** Contains directory entries and warnings from a listing request. */
    public static final class Listing {
        public final List<Entry> entries;
        public final List<String> warnings;

        /**
         * Creates a listing with the entries collected and any warnings.
         *
         * @param entries entries collected for the directory
         * @param warnings warnings from collecting directory entries
         */
        public Listing(List<Entry> entries, List<String> warnings) {
            this.entries = List.copyOf(entries);
            this.warnings = List.copyOf(warnings);
        }
    }
}
