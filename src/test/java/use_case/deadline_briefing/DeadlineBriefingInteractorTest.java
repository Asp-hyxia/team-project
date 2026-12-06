
package use_case.deadline_briefing;

import entity.AcademicDeadline;
import use_case.academic_analysis.CalendarGeneration;
import use_case.academic_analysis.AcademicDueDate;
import use_case.academic_analysis.AcademicAnalysisException;
import entity.Course;
import entity.Task;

import org.junit.jupiter.api.Test;

import use_case.find_resources.ResourceGateway;
import use_case.find_resources.ResourceListing;
import use_case.manage_task.TaskImportRequest;
import use_case.manage_task.TaskImportResult;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DeadlineBriefingInteractorTest {

    private static final long COURSE_ID = 123L;
    private static final long SECOND_COURSE_ID = 456L;

    private static final LocalDate START =
            LocalDate.of(2026, 12, 1);

    private static final LocalDate END =
            LocalDate.of(2026, 12, 10);

    // Fake Presenter
    private static class TestPresenter
            implements DeadlineBriefingOutputBoundary {

        private DeadlineBriefingOutputData outputData;
        private String errorMessage;

        @Override
        public void prepareSuccessView(
                DeadlineBriefingOutputData outputData) {

            this.outputData = outputData;
        }

        @Override
        public void prepareFailView(String errorMessage) {

            this.errorMessage = errorMessage;
        }
    }

    // Fake Resource Gateway
    private ResourceGateway createResourceGateway(
            List<Course> courses) {

        return new ResourceGateway() {

            @Override
            public List<Course> listCourses() {
                return courses;
            }

            @Override
            public ResourceListing listResources(long courseId) {
                throw new UnsupportedOperationException();
            }
        };
    }

    // Fake UC1 Task Handoff
    private DeadlineTaskGateway createTaskHandoff(
            List<Task> tasks) {

        return new DeadlineTaskGateway() {

            @Override
            public TaskImportResult importTask(
                    TaskImportRequest request) {

                throw new UnsupportedOperationException();
            }

            @Override
            public List<Task> listPersonalTasks() {
                return tasks;
            }
        };
    }

    private List<Course> defaultCourses() {

        return List.of(
                new Course(
                        COURSE_ID,
                        "Software Design",
                        "CSC207"
                )
        );
    }

    // Create fake assignment data
    private AcademicDeadline createDeadline(
            long id, String dueAt) {

        return createDeadline(id, COURSE_ID, dueAt);
    }

    private AcademicDeadline createDeadline(
            long id, long courseId, String dueAt) {

        return new AcademicDeadline(
                id,
                courseId,
                "Assignment " + id,
                Instant.parse(dueAt),
                URI.create(
                        "https://q.utoronto.ca/courses/"
                                + courseId
                                + "/assignments/"
                                + id
                )
        );
    }

    // Create fake personal task
    private Task createPersonalTask(
            String id,
            String title,
            LocalDate dueDate,
            boolean completed) {

        return new Task(
                id,
                title,
                completed,
                dueDate,
                null,
                null,
                null,
                null,
                null
        );
    }

    // Execute the interactor with fake dependencies
    private TestPresenter execute(
            DeadlineGateway gateway,
            List<Course> courses,
            List<Task> tasks,
            LocalDate startDate,
            LocalDate endDate) {

        TestPresenter presenter = new TestPresenter();

        DeadlineBriefingInteractor interactor =
                new DeadlineBriefingInteractor(
                        gateway,
                        createResourceGateway(courses),
                        createTaskHandoff(tasks),
                        presenter
                );

        interactor.execute(
                new DeadlineBriefingInputData(
                        startDate,
                        endDate
                )
        );

        return presenter;
    }

    @Test
    void testValidDateRange() {

        AcademicDeadline before = createDeadline(
                1, "2026-11-30T15:00:00Z");

        AcademicDeadline inside = createDeadline(
                2, "2026-12-05T15:00:00Z");

        AcademicDeadline after = createDeadline(
                3, "2026-12-15T15:00:00Z");

        DeadlineGateway gateway = courseId ->
                List.of(before, inside, after);

        TestPresenter presenter = execute(
                gateway,
                defaultCourses(),
                List.of(),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertDeadlines(
                List.of(inside),
                presenter.outputData.getEntries()
        );

        assertEquals(
                START,
                presenter.outputData.getStartDate()
        );

        assertEquals(
                END,
                presenter.outputData.getEndDate()
        );
    }

    @Test
    void testNullStartDate() {

        assertInvalidInput(
                null,
                END,
                "Please select a date range."
        );
    }

    @Test
    void testNullEndDate() {

        assertInvalidInput(
                START,
                null,
                "Please select a date range."
        );
    }

    @Test
    void testInvalidDateRange() {

        assertInvalidInput(
                END,
                START,
                "Invalid date range."
        );
    }

    @Test
    void testInclusiveDateRange() {

        AcademicDeadline first = createDeadline(
                1, "2026-12-01T05:00:00Z");

        AcademicDeadline last = createDeadline(
                2, "2026-12-11T04:59:00Z");

        AcademicDeadline before = createDeadline(
                3, "2026-12-01T04:59:59Z");

        AcademicDeadline after = createDeadline(
                4, "2026-12-11T05:00:00Z");

        TestPresenter presenter = execute(
                courseId -> List.of(first, last, before, after),
                defaultCourses(),
                List.of(),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertDeadlines(
                List.of(first, last),
                presenter.outputData.getEntries()
        );
    }

    @Test
    void testEmptyDeadlines() {

        TestPresenter presenter = execute(
                courseId -> List.of(),
                defaultCourses(),
                List.of(),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertTrue(
                presenter.outputData.getEntries().isEmpty()
        );
    }

    @Test
    void testDeadlineSorting() {

        AcademicDeadline first = createDeadline(
                1, "2026-12-02T15:00:00Z");

        AcademicDeadline second = createDeadline(
                2, "2026-12-05T15:00:00Z");

        AcademicDeadline third = createDeadline(
                3, "2026-12-08T15:00:00Z");

        TestPresenter presenter = execute(
                courseId -> List.of(third, first, second),
                defaultCourses(),
                List.of(),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertDeadlines(
                List.of(first, second, third),
                presenter.outputData.getEntries()
        );
    }

    @Test
    void testGatewayFailure() {

        DeadlineGateway gateway = courseId -> {
            throw new DeadlineReadException(
                    DeadlineReadException.Code
                            .ASSIGNMENTS_UNAVAILABLE
            );
        };

        TestPresenter presenter = execute(
                gateway,
                defaultCourses(),
                List.of(),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);
        assertTrue(presenter.outputData.getEntries().isEmpty());
        assertTrue(presenter.outputData.getWarnings().contains(
                "Assignments unavailable: CSC207"));
    }

    // Multiple courses
    @Test
    void testMultipleCourses() {

        Course firstCourse = new Course(
                COURSE_ID,
                "Software Design",
                "CSC207"
        );

        Course secondCourse = new Course(
                SECOND_COURSE_ID,
                "Introduction to Computer Science",
                "CSC148"
        );

        AcademicDeadline first = createDeadline(
                1,
                COURSE_ID,
                "2026-12-02T15:00:00Z"
        );

        AcademicDeadline second = createDeadline(
                2,
                SECOND_COURSE_ID,
                "2026-12-05T15:00:00Z"
        );

        DeadlineGateway gateway = courseId -> {

            if (courseId == COURSE_ID) {
                return List.of(first);
            }

            if (courseId == SECOND_COURSE_ID) {
                return List.of(second);
            }

            return List.of();
        };

        TestPresenter presenter = execute(
                gateway,
                List.of(firstCourse, secondCourse),
                List.of(),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertDeadlines(
                List.of(first, second),
                presenter.outputData.getEntries()
        );

        assertEquals(
                "CSC207",
                presenter.outputData.getEntries()
                        .get(0).courseCode
        );

        assertEquals(
                "CSC148",
                presenter.outputData.getEntries()
                        .get(1).courseCode
        );
    }

    // UC1 personal tasks
    @Test
    void testPersonalTaskIncluded() {

        Task task = createPersonalTask(
                "task-1",
                "Review Java",
                LocalDate.of(2026, 12, 4),
                false
        );

        TestPresenter presenter = execute(
                courseId -> List.of(),
                defaultCourses(),
                List.of(task),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertEquals(
                1,
                presenter.outputData.getEntries().size()
        );

        DeadlineBriefingOutputData.CalendarEntryData entry =
                presenter.outputData.getEntries().get(0);

        assertEquals("Review Java", entry.title);
        assertEquals("PERSONAL_TASK", entry.source);
        assertEquals(task.getId(), entry.taskId);
        assertEquals(task.getDueDate(), entry.dueDate);
        assertTrue(entry.addedToTodo);
        assertFalse(entry.completed);
    }

    // Tasks outside the date range
    @Test
    void testPersonalTaskOutsideDateRange() {

        Task before = createPersonalTask(
                "task-1",
                "Previous task",
                START.minusDays(1),
                false
        );

        Task after = createPersonalTask(
                "task-2",
                "Future task",
                END.plusDays(1),
                false
        );

        TestPresenter presenter = execute(
                courseId -> List.of(),
                defaultCourses(),
                List.of(before, after),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertTrue(
                presenter.outputData.getEntries().isEmpty()
        );
    }

    // Tasks without due dates
    @Test
    void testUndatedTaskExcluded() {

        Task task = createPersonalTask(
                "task-1",
                "Read textbook",
                null,
                false
        );

        TestPresenter presenter = execute(
                courseId -> List.of(),
                defaultCourses(),
                List.of(task),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertTrue(
                presenter.outputData.getEntries().isEmpty()
        );
    }

    // Completed tasks
    @Test
    void testCompletedTaskStatus() {

        Task task = createPersonalTask(
                "task-1",
                "Finish assignment",
                START,
                true
        );

        TestPresenter presenter = execute(
                courseId -> List.of(),
                defaultCourses(),
                List.of(task),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);
        assertEquals(1, presenter.outputData.getEntries().size());

        assertTrue(
                presenter.outputData.getEntries()
                        .get(0).completed
        );
    }

    // Personal tasks are available even without courses
    @Test
    void testPersonalTasksWithoutCourses() {

        Task task = createPersonalTask(
                "task-1",
                "Personal reminder",
                START,
                false
        );

        TestPresenter presenter = execute(
                courseId -> {
                    fail("Assignment gateway should not be called.");
                    return List.of();
                },
                List.of(),
                List.of(task),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);
        assertEquals(1, presenter.outputData.getEntries().size());
    }

    // Prevent duplicate calendar entries
    @Test
    void testImportedAssignmentNotDuplicated() {

        AcademicDeadline deadline = createDeadline(
                1, "2026-12-05T15:00:00Z"
        );

        String deadlineId = "canvas:assignment:1";

        Task importedTask = new Task(
                "task-1",
                deadline.getTitle(),
                false,
                null,
                deadline.getDueAt(),
                deadline.getSourceUrl(),
                "uc6:" + deadlineId,
                deadlineId,
                "CSC207"
        );

        TestPresenter presenter = execute(
                courseId -> List.of(deadline),
                defaultCourses(),
                List.of(importedTask),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertEquals(
                1,
                presenter.outputData.getEntries().size()
        );

        DeadlineBriefingOutputData.CalendarEntryData entry =
                presenter.outputData.getEntries().get(0);

        assertEquals("CANVAS_ASSIGNMENT", entry.source);
        assertEquals(deadlineId, entry.deadlineId);
        assertEquals(importedTask.getId(), entry.taskId);
        assertTrue(entry.addedToTodo);
    }

    // Imported assignment completion status
    @Test
    void testImportedAssignmentCompleted() {

        AcademicDeadline deadline = createDeadline(
                1, "2026-12-05T15:00:00Z"
        );

        String deadlineId = "canvas:assignment:1";

        Task importedTask = new Task(
                "task-1",
                deadline.getTitle(),
                true,
                null,
                deadline.getDueAt(),
                deadline.getSourceUrl(),
                "uc6:" + deadlineId,
                deadlineId,
                "CSC207"
        );

        TestPresenter presenter = execute(
                courseId -> List.of(deadline),
                defaultCourses(),
                List.of(importedTask),
                START,
                END
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);
        assertEquals(1, presenter.outputData.getEntries().size());

        DeadlineBriefingOutputData.CalendarEntryData entry =
                presenter.outputData.getEntries().get(0);

        assertTrue(entry.completed);
        assertTrue(entry.addedToTodo);
    }

    // Invalid input helper
    private void assertInvalidInput(
            LocalDate startDate,
            LocalDate endDate,
            String expectedError) {

        DeadlineGateway gateway = courseId -> {
            fail("Gateway should not be called.");
            return List.of();
        };

        TestPresenter presenter = execute(
                gateway,
                defaultCourses(),
                List.of(),
                startDate,
                endDate
        );

        assertNull(presenter.outputData);

        assertEquals(
                expectedError,
                presenter.errorMessage
        );
    }

    // Compare assignment entities with calendar DTOs
    private void assertDeadlines(
            List<AcademicDeadline> expected,
            List<DeadlineBriefingOutputData.CalendarEntryData> actual) {

        assertEquals(expected.size(), actual.size());

        for (int i = 0; i < expected.size(); i++) {

            AcademicDeadline expectedDeadline =
                    expected.get(i);

            DeadlineBriefingOutputData.CalendarEntryData actualDeadline =
                    actual.get(i);

            assertEquals(
                    "canvas:assignment:" + expectedDeadline.getId(),
                    actualDeadline.id
            );

            assertEquals(
                    expectedDeadline.getTitle(),
                    actualDeadline.title
            );

            assertEquals(
                    expectedDeadline.getDueAt(),
                    actualDeadline.dueAt
            );

            assertEquals(
                    expectedDeadline.getSourceUrl(),
                    actualDeadline.sourceUrl
            );

            assertEquals(
                    "CANVAS_ASSIGNMENT",
                    actualDeadline.source
            );
        }
    }

    // ==========================================
    // UC6 AI Calendar Tests
    // ==========================================

    private static final String SYLLABUS_ID =
            "canvas:syllabus:123";

    private static final URI SYLLABUS_URL =
            URI.create(
                    "https://q.utoronto.ca/courses/123/assignments/syllabus"
            );

    private CalendarSourceGateway createCalendarSourceGateway() {

        return new CalendarSourceGateway() {

            @Override
            public List<SourceRecord> listSyllabusSources(
                    long courseId) {

                CalendarGeneration.Source source =
                        new CalendarGeneration.Source(
                                SYLLABUS_ID,
                                CalendarGeneration.SourceKind.SYLLABUS,
                                courseId,
                                "Course Syllabus",
                                "Final Exam: December 8, 2026. "
                                        + "Assignment 1: December 7, 2026.",
                                null,
                                null
                        );

                return List.of(
                        new SourceRecord(source, SYLLABUS_URL)
                );
            }

            @Override
            public List<SourceRecord> listCanvasTodoSources(
                    long courseId) {

                return List.of();
            }
        };
    }

    private CalendarGeneration.Entry createAiEntry(
            String title,
            LocalDate date,
            String sourceId) {

        return new CalendarGeneration.Entry(
                title,
                COURSE_ID,
                AcademicDueDate.on(date),
                List.of(sourceId)
        );
    }

    private DeadlineBriefingInteractor createAiInteractor(
            DeadlineGateway gateway,
            CalendarGeneration ai,
            TestPresenter presenter,
            List<Task> tasks) {

        CalendarSourceCollector collector =
                new CalendarSourceCollector(
                        null,
                        createCalendarSourceGateway()
                );

        return new DeadlineBriefingInteractor(
                gateway,
                createResourceGateway(defaultCourses()),
                createTaskHandoff(tasks),
                presenter,
                collector,
                ai
        );
    }

    private TestPresenter executeAi(
            DeadlineGateway gateway,
            CalendarGeneration ai,
            List<Task> tasks) {

        TestPresenter presenter = new TestPresenter();

        DeadlineBriefingInteractor interactor =
                createAiInteractor(
                        gateway,
                        ai,
                        presenter,
                        tasks
                );

        interactor.execute(
                new DeadlineBriefingInputData(
                        START,
                        END,
                        true
                )
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        return presenter;
    }

    @Test
    void testAiSyllabusEventIncluded() {

        CalendarGeneration ai = request -> {

            assertTrue(request.sources.stream().anyMatch(
                    source -> SYLLABUS_ID.equals(source.id)
            ));

            return List.of(
                    createAiEntry(
                            "Final Exam",
                            LocalDate.of(2026, 12, 8),
                            SYLLABUS_ID
                    )
            );
        };

        TestPresenter presenter = executeAi(
                courseId -> List.of(),
                ai,
                List.of()
        );

        assertEquals(
                1,
                presenter.outputData.getEntries().size()
        );

        var entry = presenter.outputData.getEntries().get(0);

        assertEquals("Final Exam", entry.title);
        assertEquals("CSC207", entry.courseCode);
        assertEquals("AI_GENERATED", entry.source);

        assertEquals(
                LocalDate.of(2026, 12, 8),
                entry.dueDate
        );

        assertTrue(entry.requiresReview);
        assertFalse(entry.conflictingDates);
    }

    @Test
    void testAiSourceLinkPreserved() {

        CalendarGeneration ai = request -> List.of(
                createAiEntry(
                        "Final Exam",
                        START.plusDays(7),
                        SYLLABUS_ID
                )
        );

        TestPresenter presenter = executeAi(
                courseId -> List.of(),
                ai,
                List.of()
        );

        var entry = presenter.outputData.getEntries().get(0);

        assertEquals(SYLLABUS_URL, entry.sourceUrl);
        assertTrue(entry.sourceUrls.contains(SYLLABUS_URL));
        assertTrue(entry.sourceIds.contains(SYLLABUS_ID));
    }

    @Test
    void testAiUnknownSourceRejected() {

        CalendarGeneration ai = request -> List.of(
                createAiEntry(
                        "Unknown Event",
                        START,
                        "fake:source:999"
                )
        );

        TestPresenter presenter = executeAi(
                courseId -> List.of(),
                ai,
                List.of()
        );

        assertTrue(
                presenter.outputData.getEntries().isEmpty()
        );
    }

    @Test
    void testAiOutsideDateRangeRejected() {

        CalendarGeneration ai = request -> List.of(
                createAiEntry(
                        "Final Exam",
                        END.plusDays(1),
                        SYLLABUS_ID
                )
        );

        TestPresenter presenter = executeAi(
                courseId -> List.of(),
                ai,
                List.of()
        );

        assertTrue(
                presenter.outputData.getEntries().isEmpty()
        );
    }

    @Test
    void testAiDuplicateEntriesRemoved() {

        CalendarGeneration.Entry event = createAiEntry(
                "Final Exam",
                START.plusDays(7),
                SYLLABUS_ID
        );

        TestPresenter presenter = executeAi(
                courseId -> List.of(),
                request -> List.of(event, event),
                List.of()
        );

        assertEquals(
                1,
                presenter.outputData.getEntries().size()
        );
    }

    @Test
    void testAiConflictingDatesMarked() {

        AcademicDeadline deadline = createDeadline(
                1,
                "2026-12-05T15:00:00Z"
        );

        CalendarGeneration ai = request -> List.of(
                createAiEntry(
                        "Assignment 1",
                        LocalDate.of(2026, 12, 7),
                        SYLLABUS_ID
                )
        );

        TestPresenter presenter = executeAi(
                courseId -> List.of(deadline),
                ai,
                List.of()
        );

        var entries = presenter.outputData.getEntries();

        assertEquals(2, entries.size());

        assertTrue(entries.get(0).conflictingDates);
        assertTrue(entries.get(1).conflictingDates);

        assertTrue(entries.get(0).requiresReview);
        assertTrue(entries.get(1).requiresReview);

        assertEquals(
                deadline.getDueAt(),
                entries.get(0).dueAt
        );
    }

    @Test
    void testAiFailurePreservesExistingItems() {

        AcademicDeadline deadline = createDeadline(
                1,
                "2026-12-05T15:00:00Z"
        );

        Task task = createPersonalTask(
                "task-1",
                "Review Java",
                START,
                false
        );

        CalendarGeneration ai = request -> {
            throw new AcademicAnalysisException(
                    AcademicAnalysisException.Code.MODEL_UNAVAILABLE
            );
        };

        TestPresenter presenter = executeAi(
                courseId -> List.of(deadline),
                ai,
                List.of(task)
        );

        var entries = presenter.outputData.getEntries();

        assertEquals(2, entries.size());

        assertTrue(entries.stream().anyMatch(
                entry -> "CANVAS_ASSIGNMENT".equals(entry.source)
        ));

        assertTrue(entries.stream().anyMatch(
                entry -> "PERSONAL_TASK".equals(entry.source)
        ));

        assertTrue(
                presenter.outputData.getWarnings()
                        .stream()
                        .anyMatch(warning ->
                                warning.contains("AI generation failed"))
        );
    }

    @Test
    void testNormalRefreshDoesNotCallAi() {

        TestPresenter presenter = new TestPresenter();

        CalendarGeneration ai = request -> {
            fail("Normal refresh must not call AI.");
            return List.of();
        };

        DeadlineBriefingInteractor interactor =
                createAiInteractor(
                        courseId -> List.of(),
                        ai,
                        presenter,
                        List.of()
                );

        interactor.execute(
                new DeadlineBriefingInputData(
                        START,
                        END,
                        false
                )
        );

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);
    }

    @Test
    void testAiResultsRetainedAfterRefresh() {

        TestPresenter presenter = new TestPresenter();

        java.util.concurrent.atomic.AtomicInteger calls =
                new java.util.concurrent.atomic.AtomicInteger();

        CalendarGeneration ai = request -> {

            calls.incrementAndGet();

            return List.of(
                    createAiEntry(
                            "Final Exam",
                            START.plusDays(7),
                            SYLLABUS_ID
                    )
            );
        };

        DeadlineBriefingInteractor interactor =
                createAiInteractor(
                        courseId -> List.of(),
                        ai,
                        presenter,
                        List.of()
                );

        interactor.execute(
                new DeadlineBriefingInputData(
                        START,
                        END,
                        true
                )
        );

        assertEquals(
                1,
                presenter.outputData.getEntries().size()
        );

        interactor.execute(
                new DeadlineBriefingInputData(
                        START,
                        END,
                        false
                )
        );

        assertEquals(1, calls.get());

        assertEquals(
                1,
                presenter.outputData.getEntries().size()
        );

        assertEquals(
                "Final Exam",
                presenter.outputData.getEntries().get(0).title
        );
    }

    @Test
    void testAiWrongCourseRejected() {

        CalendarGeneration ai = request -> List.of(
                new CalendarGeneration.Entry(
                        "Final Exam",
                        SECOND_COURSE_ID,
                        AcademicDueDate.on(START),
                        List.of(SYLLABUS_ID)
                )
        );

        TestPresenter presenter = executeAi(
                courseId -> List.of(),
                ai,
                List.of()
        );

        assertTrue(
                presenter.outputData.getEntries().isEmpty()
        );
    }

    @Test
    void testOneCourseFailurePreservesOtherCourses() {
        Course firstCourse = new Course(
                COURSE_ID, "Software Design", "CSC207");

        Course secondCourse = new Course(
                SECOND_COURSE_ID, "Computer Science", "CSC148");

        AcademicDeadline deadline = createDeadline(
                2, SECOND_COURSE_ID, "2026-12-05T15:00:00Z");

        DeadlineGateway gateway = courseId -> {
            if (courseId == COURSE_ID) {
                throw new DeadlineReadException(
                        DeadlineReadException.Code.ASSIGNMENTS_UNAVAILABLE);
            }
            return List.of(deadline);
        };

        TestPresenter presenter = execute(
                gateway,
                List.of(firstCourse, secondCourse),
                List.of(),
                START,
                END);

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertDeadlines(
                List.of(deadline),
                presenter.outputData.getEntries());

        assertTrue(presenter.outputData.getWarnings().contains(
                "Assignments unavailable: CSC207"));
    }

    private TestPresenter executeWithCanvasTodo(CalendarGeneration ai) {
        CalendarSourceGateway sourceGateway =
                new CalendarSourceGateway() {
                    @Override
                    public List<SourceRecord> listSyllabusSources(
                            long courseId) {
                        return List.of();
                    }

                    @Override
                    public List<SourceRecord> listCanvasTodoSources(
                            long courseId) {

                        CalendarGeneration.Source source =
                                new CalendarGeneration.Source(
                                        "canvas:todo:123",
                                        CalendarGeneration.SourceKind.CANVAS_TODO,
                                        courseId,
                                        "Review Lecture",
                                        "",
                                        AcademicDueDate.on(START.plusDays(2)),
                                        null);

                        return List.of(new SourceRecord(
                                source,
                                URI.create("https://q.utoronto.ca/courses/123")));
                    }
                };

        TestPresenter presenter = new TestPresenter();

        DeadlineBriefingInteractor interactor =
                new DeadlineBriefingInteractor(
                        courseId -> List.of(),
                        createResourceGateway(defaultCourses()),
                        createTaskHandoff(List.of()),
                        presenter,
                        new CalendarSourceCollector(null, sourceGateway),
                        ai);

        interactor.execute(
                new DeadlineBriefingInputData(START, END, true));

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        return presenter;
    }

    @Test
    void testAiFailurePreservesKnownCanvasTodo() {
        CalendarGeneration ai = request -> {
            throw new AcademicAnalysisException(
                    AcademicAnalysisException.Code.MODEL_UNAVAILABLE);
        };

        TestPresenter presenter = executeWithCanvasTodo(ai);

        var entries = presenter.outputData.getEntries();

        assertEquals(1, entries.size());
        assertEquals("Review Lecture", entries.get(0).title);
        assertEquals("CANVAS_TODO", entries.get(0).source);
        assertEquals(START.plusDays(2), entries.get(0).dueDate);
        assertFalse(entries.get(0).requiresReview);

        assertTrue(presenter.outputData.getWarnings().stream()
                .anyMatch(warning ->
                        warning.contains("AI generation failed")));
    }

    @Test
    void testKnownCanvasTodoNotDuplicatedByAi() {
        CalendarGeneration ai = request -> List.of(
                new CalendarGeneration.Entry(
                        "Review Lecture Notes",
                        COURSE_ID,
                        AcademicDueDate.on(START.plusDays(2)),
                        List.of("canvas:todo:123")));

        TestPresenter presenter = executeWithCanvasTodo(ai);

        var entries = presenter.outputData.getEntries();

        assertEquals(1, entries.size());
        assertEquals("canvas:todo:123", entries.get(0).id);
        assertEquals("CANVAS_TODO", entries.get(0).source);
    }
}
