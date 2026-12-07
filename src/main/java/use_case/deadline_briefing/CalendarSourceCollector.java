package use_case.deadline_briefing;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import entity.AcademicDeadline;
import entity.Announcement;
import entity.Course;
import entity.Task;
import use_case.academic_analysis.AcademicDueDate;
import use_case.academic_analysis.CalendarGeneration;
import use_case.announcements.AnnouncementGateway;
import use_case.announcements.AnnouncementsException;

public final class CalendarSourceCollector {

    private final AnnouncementGateway announcementGateway;
    private final CalendarSourceGateway calendarSourceGateway;

    public CalendarSourceCollector(
            AnnouncementGateway announcementGateway,
            CalendarSourceGateway calendarSourceGateway) {

        this.announcementGateway = announcementGateway;
        this.calendarSourceGateway = calendarSourceGateway;
    }

    public Result collect(
            List<Course> courses,
            Map<Long, List<AcademicDeadline>> assignments,
            List<Task> tasks,
            LocalDate startDate,
            LocalDate endDate,
            ZoneId zone) {

        final Map<String, CalendarSourceGateway.SourceRecord> sources =
                new LinkedHashMap<>();

        final List<String> warnings = new ArrayList<>();

        for (Course course : courses) {

            final long courseId = course.getId();

            // 1. Canvas Assignments
            for (AcademicDeadline deadline :
                    assignments.getOrDefault(courseId, List.of())) {

                final AcademicDueDate due = AcademicDueDate.at(
                        deadline.getDueAt().atOffset(ZoneOffset.UTC)
                );

                final CalendarGeneration.Source source =
                        new CalendarGeneration.Source(
                                "canvas:assignment:" + deadline.getId(),
                                CalendarGeneration.SourceKind.ASSIGNMENT,
                                courseId,
                                deadline.getTitle(),
                                "",
                                due,
                                null
                        );

                add(sources, new CalendarSourceGateway.SourceRecord(
                        source, deadline.getSourceUrl()));
            }

            // 2. Canvas Announcements
            if (announcementGateway != null) {
                try {
                    final List<Announcement> announcements =
                            announcementGateway.listAnnouncements(
                                    courseId,
                                    startDate.minusDays(120),
                                    endDate
                            );

                    for (Announcement announcement : announcements) {

                        final CalendarGeneration.Source source =
                                new CalendarGeneration.Source(
                                        "canvas:announcement:"
                                                + courseId + ":"
                                                + announcement.getId(),
                                        CalendarGeneration.SourceKind.ANNOUNCEMENT,
                                        courseId,
                                        announcement.getTitle(),
                                        announcement.getContent(),
                                        null,
                                        announcement.getTime()
                                );

                        add(sources,
                                new CalendarSourceGateway.SourceRecord(
                                        source,
                                        announcement.getSourceUrl()
                                ));
                    }

                }
                catch (AnnouncementsException exception) {
                    warnings.add(
                            "Announcements unavailable: "
                                    + course.getCode()
                    );
                }
            }
            else {
                warnings.add(
                        "Announcement gateway unavailable: "
                                + course.getCode()
                );
            }

            // 3. Course Syllabus
            if (calendarSourceGateway != null) {
                try {
                    for (CalendarSourceGateway.SourceRecord record :
                            calendarSourceGateway.listSyllabusSources(courseId)) {
                        add(sources, record);
                    }
                }
                catch (DeadlineReadException exception) {
                    warnings.add(
                            "Syllabus unavailable: "
                                    + course.getCode()
                    );
                }

                // 4. Canvas To Do
                try {
                    for (CalendarSourceGateway.SourceRecord record :
                            calendarSourceGateway.listCanvasTodoSources(courseId)) {
                        add(sources, record);
                    }
                }
                catch (DeadlineReadException exception) {
                    warnings.add(
                            "Canvas To Do unavailable: "
                                    + course.getCode()
                    );
                }
            }
            else {
                warnings.add(
                        "Syllabus and Canvas To Do unavailable: "
                                + course.getCode()
                );
            }
        }

        // 5. UC1 tasks, including tasks imported from UC5
        for (Task task : tasks) {

            final AcademicDueDate due;

            if (task.getDueAt() != null) {
                due = AcademicDueDate.at(
                        task.getDueAt().atOffset(ZoneOffset.UTC)
                );
            }
            else if (task.getDueDate() != null) {
                due = AcademicDueDate.on(task.getDueDate());
            }
            else {
                continue;
            }

            if (due.dateIn(zone).isBefore(startDate)
                    || due.dateIn(zone).isAfter(endDate)) {
                continue;
            }

            final Long courseId = findCourseId(
                    courses, task.getCourseCode());

            final CalendarGeneration.Source source =
                    new CalendarGeneration.Source(
                            "personal:" + task.getId(),
                            CalendarGeneration.SourceKind.PERSONAL_TODO,
                            courseId,
                            task.getTitle(),
                            "",
                            due,
                            null
                    );

            add(sources, new CalendarSourceGateway.SourceRecord(
                    source, task.getSourceUrl()));
        }

        return new Result(
                new ArrayList<>(sources.values()),
                warnings
        );
    }

    private static void add(
            Map<String, CalendarSourceGateway.SourceRecord> sources,
            CalendarSourceGateway.SourceRecord record) {

        sources.putIfAbsent(
                record.getSource().id,
                record
        );
    }

    private static Long findCourseId(
            List<Course> courses,
            String courseCode) {

        if (courseCode == null || courseCode.isBlank()) {
            return null;
        }

        Long result = null;

        for (Course course : courses) {
            if (courseCode.equalsIgnoreCase(course.getCode())) {

                if (result != null) {
                    return null;
                }

                result = course.getId();
            }
        }

        return result;
    }

    public static final class Result {

        private final List<CalendarSourceGateway.SourceRecord> records;
        private final List<String> warnings;

        public Result(
                List<CalendarSourceGateway.SourceRecord> records,
                List<String> warnings) {

            this.records = List.copyOf(records);
            this.warnings = List.copyOf(warnings);
        }

        public List<CalendarSourceGateway.SourceRecord> getRecords() {
            return records;
        }

        public List<String> getWarnings() {
            return warnings;
        }

        public List<CalendarGeneration.Source> getSources() {

            final List<CalendarGeneration.Source> sources =
                    new ArrayList<>();

            for (CalendarSourceGateway.SourceRecord record : records) {
                sources.add(record.getSource());
            }

            return List.copyOf(sources);
        }
    }
}
