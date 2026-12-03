package use_case.deadline_briefing;

import java.time.LocalDate;

public class DeadlineBriefingInputData {


    private final long courseId;
    private final LocalDate startDate;
    private final LocalDate endDate;
    public DeadlineBriefingInputData(long courseId, LocalDate startDate, LocalDate endDate) {
        this.courseId = courseId;
        this.startDate = startDate;
        this.endDate = endDate;
    }
    public long getCourseId() {
        return courseId;
    }
    public LocalDate getStartDate() {
        return startDate;
    }
    public LocalDate getEndDate() {
        return endDate;
    }
}
