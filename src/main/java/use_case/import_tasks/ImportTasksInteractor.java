package use_case.import_tasks;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import entity.Announcement;
import use_case.announcements.AnnouncementCatalog;
import use_case.manage_task.TaskHandoffInputBoundary;
import use_case.manage_task.TaskImportRequest;
import use_case.manage_task.TaskImportResult;

/** Imports selected UC5 suggestions into UC1; UC1 still validates, deduplicates and persists. */
public final class ImportTasksInteractor implements ImportTasksInputBoundary {
    private final AnnouncementCatalog catalog;
    private final TaskHandoffInputBoundary taskHandoff;
    private final ImportTasksOutputBoundary presenter;

    public ImportTasksInteractor(AnnouncementCatalog catalog, TaskHandoffInputBoundary taskHandoff,
            ImportTasksOutputBoundary presenter) {
        this.catalog = Objects.requireNonNull(catalog);
        this.taskHandoff = Objects.requireNonNull(taskHandoff);
        this.presenter = Objects.requireNonNull(presenter);
    }

    @Override
    public void execute(ImportTasksInputData input) {
        if (input == null || input.candidates.isEmpty()) {
            presenter.presentFailure(ImportTasksOutputBoundary.Failure.INVALID_INPUT);
            return;
        }
        final List<ImportTasksOutputData.Outcome> outcomes = new ArrayList<>();
        for (ImportTasksInputData.Candidate candidate : input.candidates) {
            outcomes.add(importOne(candidate));
        }
        presenter.present(new ImportTasksOutputData(outcomes));
    }

    private ImportTasksOutputData.Outcome importOne(ImportTasksInputData.Candidate candidate) {
        if (candidate.dueDate == null && candidate.dueAt == null) {
            return outcome(candidate, ImportTasksOutputData.Status.FAILED);
        }
        final Optional<Announcement> announcement = catalog.findBySourceUrl(candidate.announcementUrl);
        if (announcement.isEmpty()) {
            return outcome(candidate, ImportTasksOutputData.Status.FAILED);
        }
        final TaskImportResult result;
        try {
            result = taskHandoff.importTask(new TaskImportRequest(
                    candidate.title,
                    candidate.dueDate,
                    candidate.dueAt,
                    announcement.get().getSourceUrl(),
                    importKey(announcement.get(), candidate),
                    null,
                    announcement.get().getCourseCode()));
        }
        catch (RuntimeException exception) {
            return outcome(candidate, ImportTasksOutputData.Status.FAILED);
        }
        return outcome(candidate, status(result));
    }

    private static ImportTasksOutputData.Status status(TaskImportResult result) {
        if (result == null) {
            return ImportTasksOutputData.Status.FAILED;
        }
        switch (result.getStatus()) {
            case CREATED:
                return ImportTasksOutputData.Status.CREATED;
            case ALREADY_EXISTS:
                return ImportTasksOutputData.Status.ALREADY_EXISTS;
            default:
                return ImportTasksOutputData.Status.FAILED;
        }
    }

    private static ImportTasksOutputData.Outcome outcome(ImportTasksInputData.Candidate candidate,
            ImportTasksOutputData.Status status) {
        return new ImportTasksOutputData.Outcome(candidate.announcementUrl, candidate.title, candidate.due,
                candidate.dueDate, candidate.dueAt, status);
    }

    /** Stable UC5 import key; mirrors the key used before the import use case existed. */
    private static String importKey(Announcement announcement, ImportTasksInputData.Candidate candidate) {
        return "uc5:" + announcement.getCourseId() + ":" + announcement.getId() + ":"
                + candidate.title.strip().toLowerCase(Locale.ROOT) + ":" + candidate.due;
    }
}
