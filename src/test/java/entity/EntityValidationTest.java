package entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

final class EntityValidationTest {
    private static final long COURSE_ID = 42L;
    private static final URI SOURCE = URI.create("https://canvas.example.edu/courses/42/pages/exam");
    private static final URI NON_CANONICAL = URI.create(SOURCE + "?preview=1");
    private static final Instant DUE = Instant.parse("2026-12-07T21:00:00Z");
    private static final LocalDate DAY = LocalDate.of(2026, 12, 7);

    @Test
    void oldSavedResourcesUseTheUnknownCourseAndKeepTheirLink() {
        final SavedResource resource = new SavedResource("exam", "Exam", SOURCE);

        assertEquals(SOURCE, resource.getSourceUrl());
        assertNull(resource.getCourseId());
        assertEquals("", resource.getNote());
    }

    @Test
    void savedResourceRejectsInvalidTitleUrlAndCourseId() {
        assertThrows(IllegalArgumentException.class, () -> new SavedResource("exam", " ", SOURCE));
        assertThrows(IllegalArgumentException.class, () -> new SavedResource("exam", "Exam", NON_CANONICAL));
        assertThrows(IllegalArgumentException.class,
                () -> new SavedResource("exam", "Exam", SOURCE, 0L, "Course", ""));
    }

    @Test
    void deadlineKeepsItsCourseAndRequiresValidIdentityAndSource() {
        final AcademicDeadline deadline = new AcademicDeadline(1L, COURSE_ID, "Exam", DUE, SOURCE);

        assertEquals(COURSE_ID, deadline.getCourseid());
        assertThrows(IllegalArgumentException.class, () -> new AcademicDeadline(0L, COURSE_ID, "Exam", DUE, SOURCE));
        assertThrows(IllegalArgumentException.class,
                () -> new AcademicDeadline(1L, COURSE_ID, "Exam", DUE, NON_CANONICAL));
    }

    @Test
    void calendarEntryRequiresIdentitySourceAndExactlyOneDeadlineRepresentation() {
        assertThrows(IllegalArgumentException.class,
                () -> calendarEntry(" ", "Exam", DAY, null, CalendarEntry.Source.AI_GENERATED));
        assertThrows(IllegalArgumentException.class,
                () -> calendarEntry("exam", " ", DAY, null, CalendarEntry.Source.AI_GENERATED));
        assertThrows(IllegalArgumentException.class,
                () -> calendarEntry("exam", "Exam", DAY, DUE, CalendarEntry.Source.AI_GENERATED));
        assertThrows(IllegalArgumentException.class,
                () -> calendarEntry("exam", "Exam", null, null, CalendarEntry.Source.AI_GENERATED));
        assertThrows(IllegalArgumentException.class, () -> calendarEntry("exam", "Exam", DAY, null, null));
    }

    @Test
    void announcementRequiresContentAndCanonicalSource() {
        assertThrows(IllegalArgumentException.class,
                () -> new Announcement("a7", COURSE_ID, "Course", DUE, "Exam", " ", SOURCE));
        assertThrows(IllegalArgumentException.class,
                () -> new Announcement("a7", COURSE_ID, "Course", DUE, "Exam", "Details", NON_CANONICAL));
    }

    private static CalendarEntry calendarEntry(String id, String title, LocalDate day, Instant due,
            CalendarEntry.Source source) {
        return new CalendarEntry(id, title, "Course", day, due, SOURCE, source, false, null, null,
                List.of("exam"), List.of(SOURCE), false, false);
    }
}
