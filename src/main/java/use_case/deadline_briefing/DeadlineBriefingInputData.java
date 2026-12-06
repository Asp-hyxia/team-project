
package use_case.deadline_briefing;

import java.time.LocalDate;

public class DeadlineBriefingInputData {

    private final LocalDate startDate;
    private final LocalDate endDate;

    public DeadlineBriefingInputData(
            LocalDate startDate,
            LocalDate endDate) {
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }
}
