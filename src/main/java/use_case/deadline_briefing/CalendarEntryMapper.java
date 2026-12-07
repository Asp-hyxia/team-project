
package use_case.deadline_briefing;

import entity.AcademicDeadline;
import entity.CalendarEntry;
import entity.Task;

public final class CalendarEntryMapper {

    private CalendarEntryMapper() {
    }

    public static CalendarEntry fromDeadline(
            AcademicDeadline deadline,
            String courseCode,
            Task importedTask) {

        final String deadlineId = "canvas:assignment:" + deadline.getId();

        return new CalendarEntry(
                deadlineId,
                deadline.getTitle(),
                courseCode,
                null,
                deadline.getDueAt(),
                deadline.getSourceUrl(),
                CalendarEntry.Source.CANVAS_ASSIGNMENT,
                importedTask != null && importedTask.isCompleted(),
                importedTask == null ? null : importedTask.getId(),
                deadlineId
        );
    }

    public static CalendarEntry fromTask(Task task) {

        if (task.getDueDate() == null && task.getDueAt() == null) {
            return null;
        }

        return new CalendarEntry(
                "personal:" + task.getId(),
                task.getTitle(),
                task.getCourseCode(),
                task.getDueDate(),
                task.getDueAt(),
                task.getSourceUrl(),
                CalendarEntry.Source.PERSONAL_TASK,
                task.isCompleted(),
                task.getId(),
                task.getDeadlineId()
        );
    }
}
