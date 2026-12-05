package end_to_end;

import data_access.InMemoryTaskRepository;
import entity.Announcement;
import entity.Task;
import interface_adapter.summarize_announcements.AnnouncementTaskImportController;
import interface_adapter.summarize_announcements.SummarizeAnnouncementsViewModel;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import use_case.academic_analysis.AcademicDueDate;
import use_case.manage_task.TaskHandoffInputBoundary;
import use_case.manage_task.TaskHandoffInteractor;

import static org.junit.jupiter.api.Assertions.*;

class Uc5ToUc1ImportTest {
    @Test
    void selectedDeadlineCandidateFlowsThroughAdapterIntoUc1AndDeduplicates() throws Exception {
        InMemoryTaskRepository repository = new InMemoryTaskRepository();
        TaskHandoffInputBoundary uc1 = new TaskHandoffInteractor(repository);
        AnnouncementTaskImportController adapter = new AnnouncementTaskImportController(uc1);
        Announcement announcement = new Announcement(
                "announcement-7", 42, "STA237 All Sections", "STA237 All Sections",
                Instant.parse("2026-12-01T15:00:00Z"), "Project update",
                "Submit the project by December 15.",
                URI.create("https://canvas.example.edu/courses/42/discussion_topics/7"));
        SummarizeAnnouncementsViewModel.DeadlineCandidate candidate =
                new SummarizeAnnouncementsViewModel.DeadlineCandidate(
                        "Submit project", "2026-12-15", "by December 15",
                        AcademicDueDate.on(LocalDate.of(2026, 12, 15)));

        assertEquals(AnnouncementTaskImportController.Outcome.CREATED,
                adapter.importCandidate(announcement, candidate));

        List<Task> tasks = uc1.listPersonalTasks();
        assertEquals(1, tasks.size());
        Task imported = tasks.get(0);
        assertEquals("Submit project", imported.getTitle());
        assertEquals(LocalDate.of(2026, 12, 15), imported.getDueDate());
        assertNull(imported.getDueAt());
        assertEquals(announcement.getSourceUrl(), imported.getSourceUrl());
        assertEquals("STA237 All Sections", imported.getCourseCode());
        assertEquals("uc5:42:announcement-7:submit project:2026-12-15", imported.getImportKey());
        assertNull(imported.getDeadlineId());

        assertEquals(AnnouncementTaskImportController.Outcome.ALREADY_EXISTS,
                adapter.importCandidate(announcement, candidate));
        assertEquals(1, uc1.listPersonalTasks().size());
    }

    @Test
    void candidateWithoutExplicitDueDateCannotBeImported() throws Exception {
        InMemoryTaskRepository repository = new InMemoryTaskRepository();
        AnnouncementTaskImportController adapter = new AnnouncementTaskImportController(
                new TaskHandoffInteractor(repository));
        Announcement announcement = new Announcement(
                "announcement-8", 42, "STA237", "STA237",
                Instant.parse("2026-12-01T15:00:00Z"), "Project update",
                "Submit the project soon.",
                URI.create("https://canvas.example.edu/courses/42/discussion_topics/8"));
        SummarizeAnnouncementsViewModel.DeadlineCandidate undated =
                new SummarizeAnnouncementsViewModel.DeadlineCandidate(
                        "Submit project", "", "Submit the project soon", null);

        assertEquals(AnnouncementTaskImportController.Outcome.FAILED,
                adapter.importCandidate(announcement, undated));
        assertTrue(repository.findAll().isEmpty());
    }
}
