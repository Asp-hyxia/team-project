package end_to_end;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import data_access.InMemoryAnnouncementCatalog;
import data_access.InMemoryTaskRepository;
import entity.Announcement;
import entity.Task;
import interface_adapter.summarize_announcements.AnnouncementTaskImportController;
import interface_adapter.summarize_announcements.ImportTasksPresenter;
import interface_adapter.summarize_announcements.ImportTasksViewModel;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsViewModel;
import use_case.import_tasks.ImportTasksInteractor;
import use_case.manage_task.TaskHandoffInputBoundary;
import use_case.manage_task.TaskHandoffInteractor;

class Uc5ToUc1ImportTest {
    private static final Announcement ANNOUNCEMENT = new Announcement(
            "announcement-7", 42, "STA237 All Sections", "STA237 All Sections",
            Instant.parse("2026-12-01T15:00:00Z"), "Project update",
            "Submit the project by December 15.",
            URI.create("https://canvas.example.edu/courses/42/discussion_topics/7"));

    @Test
    void selectedCandidateFlowsThroughUc5ImportUseCaseIntoUc1AndDeduplicates() {
        final Fixture fixture = new Fixture();

        fixture.controller.importSelected(List.of(datedCandidate()));

        assertEquals(1, fixture.model.getState().outcomes.size());
        assertEquals(ImportTasksViewModel.Status.CREATED, fixture.model.getState().outcomes.get(0).status);
        assertEquals("Added 1, already in To-Do 0, failed 0.", fixture.model.getState().message);

        final List<Task> tasks = fixture.repository.findAll();
        assertEquals(1, tasks.size());
        final Task imported = tasks.get(0);
        assertEquals("Submit project", imported.getTitle());
        assertEquals(LocalDate.of(2026, 12, 15), imported.getDueDate());
        assertNull(imported.getDueAt());
        assertEquals(ANNOUNCEMENT.getSourceUrl(), imported.getSourceUrl());
        assertEquals("STA237 All Sections", imported.getCourseCode());
        assertEquals("uc5:42:announcement-7:submit project:2026-12-15", imported.getImportKey());
        assertNull(imported.getDeadlineId());

        fixture.controller.importSelected(List.of(datedCandidate()));

        assertEquals(ImportTasksViewModel.Status.ALREADY_EXISTS, fixture.model.getState().outcomes.get(0).status);
        assertEquals("Added 0, already in To-Do 1, failed 0.", fixture.model.getState().message);
        assertEquals(1, fixture.repository.findAll().size());
    }

    @Test
    void candidateWithoutDueDateIsRejectedByTheImportUseCase() {
        final Fixture fixture = new Fixture();
        final SummarizeAnnouncementsViewModel.DeadlineCandidate undated =
                new SummarizeAnnouncementsViewModel.DeadlineCandidate(
                        "Submit project", "", "Submit the project soon", null, null,
                        ANNOUNCEMENT.getSourceUrl().toString());

        fixture.controller.importSelected(List.of(undated));

        assertEquals(ImportTasksViewModel.Status.FAILED, fixture.model.getState().outcomes.get(0).status);
        assertEquals("Added 0, already in To-Do 0, failed 1.", fixture.model.getState().message);
        assertTrue(fixture.repository.findAll().isEmpty());
    }

    private static SummarizeAnnouncementsViewModel.DeadlineCandidate datedCandidate() {
        return new SummarizeAnnouncementsViewModel.DeadlineCandidate(
                "Submit project", "2026-12-15", "by December 15",
                LocalDate.of(2026, 12, 15), null, ANNOUNCEMENT.getSourceUrl().toString());
    }

    private static final class Fixture {
        private final InMemoryTaskRepository repository = new InMemoryTaskRepository();
        private final ImportTasksViewModel model = new ImportTasksViewModel();
        private final AnnouncementTaskImportController controller;

        private Fixture() {
            final InMemoryAnnouncementCatalog catalog = new InMemoryAnnouncementCatalog();
            catalog.replaceAll(List.of(ANNOUNCEMENT));
            final TaskHandoffInputBoundary uc1 = new TaskHandoffInteractor(repository);
            final ImportTasksInteractor interactor = new ImportTasksInteractor(
                    catalog, uc1, new ImportTasksPresenter(model));
            controller = new AnnouncementTaskImportController(interactor, Runnable::run, failure -> { });
        }
    }
}
