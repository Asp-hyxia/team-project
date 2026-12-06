package interface_adapter.browse_course;

import java.net.URI;
import java.util.List;

/** Directory data shared by the browsing controller and Swing tree. */
public final class BrowseCourseDirectory {
    private BrowseCourseDirectory() {
    }

    /** Identifies supported expandable course sections. */
    public enum Section {
        MODULES,
        PAGES,
        FILES
    }

    /** Describes one Canvas navigation tab. */
    public static final class Tab {
        public final String title;
        public final Section section;
        public final URI source;

        Tab(String title, Section section, URI source) {
            this.title = title;
            this.section = section;
            this.source = source;
        }
    }

    /** Describes an item in the browsing directory. */
    public static final class Row {
        public final String title;
        public final long moduleId;
        public final int indent;
        public final URI source;

        Row(String title, long moduleId, int indent, URI source) {
            this.title = title;
            this.moduleId = moduleId;
            this.indent = indent;
            this.source = source;
        }
    }

    /** Holds directory rows and any loading warnings or error. */
    public static final class Directory {
        public final List<Row> rows;
        public final List<String> warnings;
        public final String error;

        Directory(List<Row> rows, List<String> warnings, String error) {
            this.rows = rows;
            this.warnings = warnings;
            this.error = error;
        }
    }
}
