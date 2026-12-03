package use_case.deadline_briefing;

import entity.AcademicDeadline;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DeadlineBriefingInteractorTest {

    private static final long COURSE_ID = 123L;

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

    // Create fake assignment data
    private AcademicDeadline createDeadline(
            long id, String dueAt) {

        return new AcademicDeadline(
                id,
                COURSE_ID,
                "Assignment " + id,
                Instant.parse(dueAt),
                URI.create(
                        "https://q.utoronto.ca/courses/123/assignments/"
                                + id
                )
        );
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

        TestPresenter presenter = new TestPresenter();

        DeadlineBriefingInteractor interactor =
                new DeadlineBriefingInteractor(
                        gateway, presenter);

        interactor.execute(
                new DeadlineBriefingInputData(
                        COURSE_ID, START, END));

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertDeadlines(
                List.of(inside),
                presenter.outputData.getDeadlines());

        assertEquals(
                START,
                presenter.outputData.getStartDate());

        assertEquals(
                END,
                presenter.outputData.getEndDate());
    }

    @Test
    void testInvalidCourseId() {

        assertInvalidInput(
                0, START, END,
                "Invalid course ID");
    }

    @Test
    void testNullStartDate() {

        assertInvalidInput(
                COURSE_ID, null, END,
                "Please select a date range.");
    }

    @Test
    void testNullEndDate() {

        assertInvalidInput(
                COURSE_ID, START, null,
                "Please select a date range.");
    }

    @Test
    void testInvalidDateRange() {

        assertInvalidInput(
                COURSE_ID, END, START,
                "Invalid date range.");
    }

    @Test
    void testInclusiveDateRange() {

        AcademicDeadline first = createDeadline(
                1, "2026-12-01T05:00:00Z");

        AcademicDeadline last = createDeadline(
                2, "2026-12-11T04:59:00Z");

        DeadlineGateway gateway = courseId ->
                List.of(first, last);

        TestPresenter presenter = new TestPresenter();

        DeadlineBriefingInteractor interactor =
                new DeadlineBriefingInteractor(
                        gateway, presenter);

        interactor.execute(
                new DeadlineBriefingInputData(
                        COURSE_ID, START, END));

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertDeadlines(
                List.of(first, last),
                presenter.outputData.getDeadlines());
    }

    @Test
    void testEmptyDeadlines() {

        DeadlineGateway gateway = courseId ->
                List.of();

        TestPresenter presenter = new TestPresenter();

        DeadlineBriefingInteractor interactor =
                new DeadlineBriefingInteractor(
                        gateway, presenter);

        interactor.execute(
                new DeadlineBriefingInputData(
                        COURSE_ID, START, END));

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertTrue(
                presenter.outputData
                        .getDeadlines().isEmpty());
    }

    @Test
    void testDeadlineSorting() {

        AcademicDeadline first = createDeadline(
                1, "2026-12-02T15:00:00Z");

        AcademicDeadline second = createDeadline(
                2, "2026-12-05T15:00:00Z");

        AcademicDeadline third = createDeadline(
                3, "2026-12-08T15:00:00Z");

        DeadlineGateway gateway = courseId ->
                List.of(third, first, second);

        TestPresenter presenter = new TestPresenter();

        DeadlineBriefingInteractor interactor =
                new DeadlineBriefingInteractor(
                        gateway, presenter);

        interactor.execute(
                new DeadlineBriefingInputData(
                        COURSE_ID, START, END));

        assertNotNull(presenter.outputData);
        assertNull(presenter.errorMessage);

        assertDeadlines(
                List.of(first, second, third),
                presenter.outputData.getDeadlines());
    }

    @Test
    void testGatewayFailure() {

        DeadlineGateway gateway = courseId -> {
            throw new DeadlineReadException(
                    DeadlineReadException.Code
                            .ASSIGNMENTS_UNAVAILABLE);
        };

        TestPresenter presenter = new TestPresenter();

        DeadlineBriefingInteractor interactor =
                new DeadlineBriefingInteractor(
                        gateway, presenter);

        interactor.execute(
                new DeadlineBriefingInputData(
                        COURSE_ID, START, END));

        assertNull(presenter.outputData);

        assertEquals(
                "Unable to read assignment deadlines.",
                presenter.errorMessage);
    }

    // Helper method for invalid input tests
    private void assertInvalidInput(
            long courseId,
            LocalDate startDate,
            LocalDate endDate,
            String expectedError) {

        DeadlineGateway gateway = id -> {
            fail("Gateway should not be called.");
            return List.of();
        };

        TestPresenter presenter = new TestPresenter();

        DeadlineBriefingInteractor interactor =
                new DeadlineBriefingInteractor(
                        gateway, presenter);

        interactor.execute(
                new DeadlineBriefingInputData(
                        courseId, startDate, endDate));

        assertNull(presenter.outputData);

        assertEquals(
                expectedError,
                presenter.errorMessage);
    }

    // Compare entities with output DTOs
    private void assertDeadlines(
            List<AcademicDeadline> expected,
            List<DeadlineBriefingOutputData.DeadlineData> actual) {

        assertEquals(expected.size(), actual.size());

        for (int i = 0; i < expected.size(); i++) {

            AcademicDeadline expectedDeadline =
                    expected.get(i);

            DeadlineBriefingOutputData.DeadlineData actualDeadline =
                    actual.get(i);

            assertEquals(
                    expectedDeadline.getId(),
                    actualDeadline.id);

            assertEquals(
                    expectedDeadline.getTitle(),
                    actualDeadline.title);

            assertEquals(
                    expectedDeadline.getDueAt(),
                    actualDeadline.dueAt);

            assertEquals(
                    expectedDeadline.getSourceUrl(),
                    actualDeadline.sourceUrl);
        }
    }
}