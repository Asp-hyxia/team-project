package use_case.academic_analysis;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Proposes calendar entries from source records already collected by the caller. */
@FunctionalInterface
public interface CalendarGeneration {
    /** Includes each source with an explicit due value in the requested window on success. */
    List<Entry> generate(Request request) throws AcademicAnalysisException;

    enum SourceKind { ANNOUNCEMENT, SYLLABUS, CANVAS_TODO, PERSONAL_TODO, ASSIGNMENT, DEADLINE_EVIDENCE }

    final class Request {
        public final List<Long> courseIds;
        public final LocalDate startDate;
        public final LocalDate endDate;
        public final ZoneId zone;
        public final List<Source> sources;

        public Request(List<Long> courseIds, LocalDate startDate, LocalDate endDate, ZoneId zone,
                       List<Source> sources) {
            this.courseIds = List.copyOf(courseIds);
            this.startDate = Objects.requireNonNull(startDate);
            this.endDate = Objects.requireNonNull(endDate);
            this.zone = Objects.requireNonNull(zone);
            this.sources = List.copyOf(sources);
            final Set<Long> selected = new HashSet<>(this.courseIds);
            if (startDate.isAfter(endDate) || selected.size() != this.courseIds.size()
                    || selected.stream().anyMatch(id -> id <= 0)) {
                throw new IllegalArgumentException("Calendar needs an ordered date range and distinct course IDs.");
            }
            final Set<String> sourceIds = new HashSet<>();
            for (Source source : this.sources) {
                if ((source.courseId != null && !selected.contains(source.courseId)) || !sourceIds.add(source.id)) {
                    throw new IllegalArgumentException("Calendar sources must be in scope with distinct IDs.");
                }
            }
        }
    }

    final class Source {
        public final String id;
        public final SourceKind kind;
        public final Long courseId;
        public final String title;
        public final String text;
        public final AcademicDueDate due;
        public final Instant postedAt;

        public Source(String id, SourceKind kind, Long courseId, String title, String text, AcademicDueDate due,
                      Instant postedAt) {
            this.id = Objects.requireNonNull(id);
            this.kind = Objects.requireNonNull(kind);
            this.courseId = courseId;
            this.title = Objects.requireNonNull(title);
            this.text = Objects.requireNonNull(text);
            this.due = due;
            this.postedAt = postedAt;
            if (id.isBlank() || title.isBlank() || (courseId == null && kind != SourceKind.PERSONAL_TODO)) {
                throw new IllegalArgumentException("Calendar source needs an ID, title, and course when applicable.");
            }
        }
    }

    final class Entry {
        public final String title;
        public final Long courseId;
        public final AcademicDueDate due;
        public final List<String> sourceIds;

        public Entry(String title, Long courseId, AcademicDueDate due, List<String> sourceIds) {
            this.title = Objects.requireNonNull(title);
            this.courseId = courseId;
            this.due = due;
            this.sourceIds = List.copyOf(sourceIds);
        }
    }
}
