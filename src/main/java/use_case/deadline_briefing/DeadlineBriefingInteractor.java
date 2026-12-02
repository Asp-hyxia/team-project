package use_case.deadline_briefing;

import entity.AcademicDeadline;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;
import java.time.LocalDate;
import java.time.ZoneId;

public class DeadlineBriefingInteractor implements DeadlineBriefingInputBoundary{
    private final DeadlineGateway gateway;
    private final DeadlineBriefingOutputBoundary presenter;
    public DeadlineBriefingInteractor(DeadlineGateway gateway, DeadlineBriefingOutputBoundary presenter) {
        this.gateway = gateway;
        this.presenter = presenter;
    }
    @Override
    public void execute(DeadlineBriefingInputData inputData) {
        long courseId = inputData.getCourseId();
        LocalDate startDate = inputData.getStartDate();
        LocalDate endDate = inputData.getEndDate();
        if (courseId <= 0){
            presenter.prepareFailView("Invalid course ID");
            return;
        }
        if (startDate == null || endDate == null) {
            presenter.prepareFailView("Please select a date range.");
            return;
        }
        if (startDate.isAfter(endDate)) {
            presenter.prepareFailView("Invalid date range.");
            return;
        }
        List<AcademicDeadline> deadlines;
        try{
            deadlines = gateway.listAssignmentDeadlines(courseId);
        } catch (DeadlineReadException e){
            presenter.prepareFailView("Unable to read assignment deadlines.");
            return;
        }
        ZoneId zone = ZoneId.of("America/Toronto");
        List<AcademicDeadline> filteredDeadlines = new ArrayList<>();
        for (AcademicDeadline deadline : deadlines) {
            LocalDate dueDate = deadline.getDueAt()
                    .atZone(zone)
                    .toLocalDate();
            if (!dueDate.isBefore(startDate)
                    && !dueDate.isAfter(endDate)) {
                filteredDeadlines.add(deadline);
            }
        }
        filteredDeadlines.sort(
                Comparator.comparing(AcademicDeadline::getDueAt)
        );
        DeadlineBriefingOutputData outputData =
                new DeadlineBriefingOutputData(
                        filteredDeadlines,
                        startDate,
                        endDate
                );

        presenter.prepareSuccessView(outputData);
    }
}
