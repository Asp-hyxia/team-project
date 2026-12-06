package use_case.deadline_briefing;

import java.time.LocalDate;

public class DeadlineBriefingInputData {

    private final LocalDate startDate;
    private final LocalDate endDate;
    private final boolean generateWithAi;

    public DeadlineBriefingInputData(
            LocalDate startDate,
            LocalDate endDate) {

        this(startDate, endDate, false);
    }

    public DeadlineBriefingInputData(
            LocalDate startDate,
            LocalDate endDate,
            boolean generateWithAi) {

        this.startDate = startDate;
        this.endDate = endDate;
        this.generateWithAi = generateWithAi;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public boolean isGenerateWithAi() {
        return generateWithAi;
    }
}