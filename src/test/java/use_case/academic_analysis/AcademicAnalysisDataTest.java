package use_case.academic_analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;

import use_case.academic_analysis.CalendarGeneration.Request;
import use_case.academic_analysis.CalendarGeneration.Source;
import use_case.academic_analysis.CalendarGeneration.SourceKind;

final class AcademicAnalysisDataTest {
    private static final long COURSE_ID = 42L;
    private static final LocalDate DAY = LocalDate.of(2026, 12, 7);

    @Test
    void allDayDatesCompareByDateAndDoNotEqualAnExactDeadline() {
        final AcademicDueDate allDay = AcademicDueDate.on(DAY);
        final AcademicDueDate exact = AcademicDueDate.at(OffsetDateTime.parse("2026-12-07T00:00:00Z"));

        assertEquals(AcademicDueDate.on(DAY), allDay);
        assertEquals(AcademicDueDate.on(DAY).hashCode(), allDay.hashCode());
        assertNotEquals(allDay, DAY.toString());
        assertNotEquals(exact, allDay);
        assertNotEquals(allDay, exact);
    }

    @Test
    void equalExactDeadlinesWithDifferentOffsetsHaveTheSameHashCode() {
        final AcademicDueDate utc = AcademicDueDate.at(OffsetDateTime.parse("2026-12-07T00:00:00Z"));
        final AcademicDueDate toronto = AcademicDueDate.at(OffsetDateTime.parse("2026-12-06T19:00:00-05:00"));

        assertEquals(utc, toronto);
        assertEquals(utc.hashCode(), toronto.hashCode());
    }

    @Test
    void calendarRequestRejectsReversedDatesAndDuplicateCourses() {
        assertThrows(IllegalArgumentException.class,
                () -> new Request(List.of(COURSE_ID), DAY.plusDays(1), DAY, ZoneOffset.UTC, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new Request(List.of(COURSE_ID, COURSE_ID), DAY, DAY, ZoneOffset.UTC, List.of()));
    }

    @Test
    void calendarRequestRejectsOutOfScopeAndDuplicateSources() {
        final Source source = new Source("ann-7", SourceKind.ANNOUNCEMENT, COURSE_ID, "Exam", "Details", null, null);

        assertThrows(IllegalArgumentException.class,
                () -> new Request(List.of(COURSE_ID + 1), DAY, DAY, ZoneOffset.UTC, List.of(source)));
        assertThrows(IllegalArgumentException.class,
                () -> new Request(List.of(COURSE_ID), DAY, DAY, ZoneOffset.UTC, List.of(source, source)));
    }

    @Test
    void courseSourceRequiresAnIdTitleAndCourse() {
        assertThrows(IllegalArgumentException.class,
                () -> new Source("", SourceKind.ANNOUNCEMENT, COURSE_ID, "Exam", "Details", null, null));
        assertThrows(IllegalArgumentException.class,
                () -> new Source("ann-7", SourceKind.ANNOUNCEMENT, COURSE_ID, "", "Details", null, null));
        assertThrows(IllegalArgumentException.class,
                () -> new Source("ann-7", SourceKind.ANNOUNCEMENT, null, "Exam", "Details", null, null));
    }
}
