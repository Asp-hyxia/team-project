package interface_adapter.summarize_announcements;

import entity.Announcement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import use_case.academic_analysis.AcademicDueDate;
import use_case.manage_task.TaskHandoffInputBoundary;
import use_case.manage_task.TaskImportRequest;
import use_case.manage_task.TaskImportResult;

/** Translates a selected UC5 deadline candidate into UC1's task import request. */
public final class AnnouncementTaskImportController {
    public enum Outcome { CREATED, ALREADY_EXISTS, FAILED }

    private final TaskHandoffInputBoundary taskHandoff;

    public AnnouncementTaskImportController(TaskHandoffInputBoundary taskHandoff) {
        this.taskHandoff = taskHandoff;
    }

    public Outcome importCandidate(Announcement announcement,
            SummarizeAnnouncementsViewModel.DeadlineCandidate candidate) {
        if (announcement == null || candidate == null || candidate.dueDate == null) {
            return Outcome.FAILED;
        }

        try {
            TaskImportResult result = taskHandoff.importTask(toImportRequest(announcement, candidate));
            if (result == null) { return Outcome.FAILED; }
            if (result.getStatus() == TaskImportResult.Status.CREATED) { return Outcome.CREATED; }
            if (result.getStatus() == TaskImportResult.Status.ALREADY_EXISTS) { return Outcome.ALREADY_EXISTS; }
            return Outcome.FAILED;
        } catch (RuntimeException exception) {
            return Outcome.FAILED;
        }
    }

    private TaskImportRequest toImportRequest(Announcement announcement,
            SummarizeAnnouncementsViewModel.DeadlineCandidate candidate) {
        AcademicDueDate due = candidate.dueDate;
        LocalDate dueDate = due.dateTime == null ? due.date : null;
        Instant dueAt = due.dateTime == null ? null : due.dateTime.toInstant();
        return new TaskImportRequest(candidate.title, dueDate, dueAt,
                announcement.getSourceUrl(), candidateKey(announcement, candidate), null,
                announcement.getCourseCode());
    }

    public String candidateKey(Announcement announcement,
            SummarizeAnnouncementsViewModel.DeadlineCandidate candidate) {
        return "uc5:" + announcement.getCourseId() + ":" + announcement.getId() + ":"
                + candidate.title.strip().toLowerCase(Locale.ROOT) + ":" + candidate.dueDate;
    }
}
