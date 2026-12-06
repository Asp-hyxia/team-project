
package use_case.deadline_briefing;

import entity.AcademicDeadline;
import entity.CalendarEntry;
import entity.Course;
import entity.Task;

import use_case.find_resources.ResourceGateway;
import use_case.find_resources.DiscoveryException;
import use_case.manage_task.TaskHandoffInputBoundary;
import use_case.manage_task.TaskStorageException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.HashSet;
import java.util.Comparator;

public class DeadlineBriefingInteractor
        implements DeadlineBriefingInputBoundary {

    private final DeadlineGateway gateway;
    private final ResourceGateway resourceGateway;
    private final TaskHandoffInputBoundary taskHandoff;
    private final DeadlineBriefingOutputBoundary presenter;

    public DeadlineBriefingInteractor(
            DeadlineGateway gateway,
            ResourceGateway resourceGateway,
            TaskHandoffInputBoundary taskHandoff,
            DeadlineBriefingOutputBoundary presenter) {

        this.gateway = gateway;
        this.resourceGateway = resourceGateway;
        this.taskHandoff = taskHandoff;
        this.presenter = presenter;
    }

    @Override
    public void execute(DeadlineBriefingInputData inputData) {

        LocalDate startDate = inputData.getStartDate();
        LocalDate endDate = inputData.getEndDate();

        if (startDate == null || endDate == null) {
            presenter.prepareFailView("Please select a date range.");
            return;
        }

        if (startDate.isAfter(endDate)) {
            presenter.prepareFailView("Invalid date range.");
            return;
        }

        ZoneId zone = ZoneId.of("America/Toronto");

        List<CalendarEntry> entries = new ArrayList<>();

        try {
            List<Task> tasks = taskHandoff.listPersonalTasks();

            Map<String, Task> importedTasks = new HashMap<>();

            for (Task task : tasks) {
                if (task.getDeadlineId() != null) {
                    importedTasks.put(task.getDeadlineId(), task);
                }
            }

            Set<String> matchedTaskIds = new HashSet<>();

            List<Course> courses = resourceGateway.listCourses();

            for (Course course : courses) {

                List<AcademicDeadline> deadlines =
                        gateway.listAssignmentDeadlines(course.getId());

                for (AcademicDeadline deadline : deadlines) {

                    String deadlineId =
                            "canvas:assignment:" + deadline.getId();

                    Task importedTask = importedTasks.get(deadlineId);

                    CalendarEntry entry =
                            CalendarEntryMapper.fromDeadline(
                                    deadline,
                                    course.getCode(),
                                    importedTask
                            );

                    if (isWithinRange(entry, startDate, endDate, zone)) {

                        entries.add(entry);

                        if (importedTask != null) {
                            matchedTaskIds.add(importedTask.getId());
                        }
                    }
                }
            }

            for (Task task : tasks) {

                if (matchedTaskIds.contains(task.getId())) {
                    continue;
                }

                CalendarEntry entry =
                        CalendarEntryMapper.fromTask(task);

                if (entry != null
                        && isWithinRange(entry, startDate, endDate, zone)) {

                    entries.add(entry);
                }
            }

        } catch (DiscoveryException
                 | DeadlineReadException
                 | TaskStorageException e) {

            presenter.prepareFailView(
                    "Unable to load calendar items.");
            return;
        }

        entries.sort(
                Comparator.comparing(
                        (CalendarEntry entry) ->
                                entry.getCalendarDate(zone)
                ).thenComparing(
                        CalendarEntry::getDueAt,
                        Comparator.nullsFirst(Comparator.naturalOrder())
                ).thenComparing(CalendarEntry::getTitle)
        );

        DeadlineBriefingOutputData outputData =
                new DeadlineBriefingOutputData(
                        entries,
                        startDate,
                        endDate
                );

        presenter.prepareSuccessView(outputData);
    }

    private boolean isWithinRange(
            CalendarEntry entry,
            LocalDate startDate,
            LocalDate endDate,
            ZoneId zone) {

        LocalDate date = entry.getCalendarDate(zone);

        return !date.isBefore(startDate)
                && !date.isAfter(endDate);
    }
}
