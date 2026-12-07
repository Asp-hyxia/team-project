package use_case.deadline_briefing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import entity.Announcement;
import entity.Course;
import entity.Task;
import use_case.academic_analysis.AcademicDueDate;
import use_case.academic_analysis.CalendarGeneration.Entry;
import use_case.academic_analysis.CalendarGeneration.Source;
import use_case.academic_analysis.CalendarGeneration.SourceKind;
import use_case.announcements.AnnouncementsException;
import use_case.deadline_briefing.CalendarSourceGateway.SourceRecord;

final class CalendarSourcesTest {
    private static final long COURSE_ID = 42L;
    private static final long OTHER_ID = 43L;
    private static final LocalDate DAY = LocalDate.of(2026, 12, 7);
    private static final Instant DUE = Instant.parse("2026-12-07T21:00:00Z");
    private static final URI URL = URI.create("https://canvas.example.edu/courses/42/pages/exam");
    private static final Course COURSE = new Course(COURSE_ID, "Software Design", "CSC207");

    @Test
    void collectsAnnouncementsAndMatchesTimedTasksByCourseCode() {
        final Announcement announcement = new Announcement("a1", COURSE_ID, "Software Design", DUE,
                "Exam", "Bring your notes", URL);
        final CalendarSourceCollector collector = new CalendarSourceCollector((courseId, start, end) -> {
            assertEquals(COURSE_ID, courseId);
            assertEquals(DAY.minusDays(120), start);
            assertEquals(DAY, end);
            return List.of(announcement);
        }, null);
        final Task timed = new Task("exam", "Exam", false, null, DUE, URL, null, null, "csc207");
        final Task outside = new Task("past", "Past task", false, DAY.minusDays(1), null, null, null, null);

        final Task future = new Task("future", "Future task", false, DAY.plusDays(1), null, null, null, null);
        final CalendarSourceCollector.Result result = collector.collect(List.of(COURSE), Map.of(),
                List.of(timed, outside, future), DAY, DAY, ZoneOffset.UTC);

        assertEquals(List.of("Syllabus and Canvas To Do unavailable: CSC207"), result.getWarnings());
        assertEquals(2, result.getRecords().size());
        final Source announcementSource = result.getRecords().get(0).getSource();
        assertEquals("canvas:announcement:42:a1", announcementSource.id);
        assertEquals("Bring your notes", announcementSource.text);
        assertEquals(URL, result.getRecords().get(0).getSourceUrl());
        final Source taskSource = result.getRecords().get(1).getSource();
        assertEquals("personal:exam", taskSource.id);
        assertEquals(COURSE_ID, taskSource.courseId);
        assertEquals(DUE, taskSource.due.dateTime.toInstant());
    }

    @Test
    void partialCanvasFailuresKeepPersonalTasksEvenWithAmbiguousCourseCodes() {
        final CalendarSourceCollector collector = new CalendarSourceCollector((courseId, start, end) -> {
            throw new AnnouncementsException(AnnouncementsException.Code.ANNOUNCEMENTS_UNAVAILABLE);
        }, new CalendarSourceGateway() {
            @Override
            public List<SourceRecord> listSyllabusSources(long courseId) throws DeadlineReadException {
                throw new DeadlineReadException(DeadlineReadException.Code.INVALID_RESPONSE);
            }

            @Override
            public List<SourceRecord> listCanvasTodoSources(long courseId) throws DeadlineReadException {
                throw new DeadlineReadException(DeadlineReadException.Code.INVALID_RESPONSE);
            }
        });
        final Course duplicate = new Course(OTHER_ID, "Another section", "CSC207");
        final Task task = new Task("exam", "Exam", false, DAY, null, null, null, null, "CSC207");

        final CalendarSourceCollector.Result result =
                collector.collect(List.of(COURSE, duplicate), Map.of(), List.of(task), DAY, DAY, ZoneOffset.UTC);

        final List<String> expected = List.of("Announcements unavailable: CSC207", "Syllabus unavailable: CSC207",
                "Canvas To Do unavailable: CSC207");
        assertEquals(6, result.getWarnings().size());
        assertEquals(expected, result.getWarnings().subList(0, 3));
        assertEquals(expected, result.getWarnings().subList(3, 6));
        assertEquals(1, result.getSources().size());
        assertNull(result.getSources().get(0).courseId);
    }

    @Test
    void rejectsConflictingEvidenceAndKeepsDistinctValidEntries() {
        final AcademicDueDate date = AcademicDueDate.on(DAY);
        final List<SourceRecord> records = List.of(
                new SourceRecord(new Source("course", SourceKind.SYLLABUS, COURSE_ID, "Exam", "", date, null), URL),
                new SourceRecord(new Source("other", SourceKind.SYLLABUS, OTHER_ID, "Other", "", date, null), URL),
                new SourceRecord(new Source("personal", SourceKind.PERSONAL_TODO, null, "Study", "", date, null), null));
        final Entry exam = new Entry("Exam", COURSE_ID, date, List.of("course"));
        final Entry study = new Entry("Study", null, date, List.of("personal"));
        final List<Entry> proposals = List.of(
                new Entry("No source", COURSE_ID, date, List.of()),
                new Entry("Two courses", COURSE_ID, date, List.of("course", "other")),
                new Entry("Mixed", COURSE_ID, date, List.of("course", "personal")),
                new Entry("Wrong date", COURSE_ID, AcademicDueDate.on(DAY.plusDays(1)), List.of("course")),
                exam, new Entry(" exam ", COURSE_ID, date, List.of("course")), study);

        final List<Entry> accepted = new CalendarReconciler()
                .reconcile(proposals, records, DAY, DAY.plusDays(1), ZoneOffset.UTC);

        assertEquals(List.of(exam, study), accepted);
    }
}
