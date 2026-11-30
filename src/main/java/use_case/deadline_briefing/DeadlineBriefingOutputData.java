package use_case.deadline_briefing;

import entity.AcademicDeadline;
import java.util.List;
import java.time.LocalDate;

public class DeadlineBriefingOutputData {
    private final List<AcademicDeadline> deadlines;
    private final LocalDate startDate;
    private final LocalDate endDate;
    public DeadlineBriefingOutputData(List<AcademicDeadline> deadlines, LocalDate startDate, LocalDate endDate) {
        this.deadlines = List.copyOf(deadlines);
        this.startDate = startDate;
        this.endDate = endDate;
    }
    public List<AcademicDeadline> getDeadlines() {
        return deadlines;
    }
    public LocalDate getStartDate() {
        return startDate;
    }
    public LocalDate getEndDate() {
        return endDate;
    }
}
