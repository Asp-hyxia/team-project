
package interface_adapter.deadline_briefing;

import java.util.ArrayList;
import java.util.List;

import use_case.deadline_briefing.DeadlineBriefingOutputBoundary;
import use_case.deadline_briefing.DeadlineBriefingOutputData;

public class DeadlineBriefingPresenter
        implements DeadlineBriefingOutputBoundary {

    private final DeadlineBriefingViewModel viewModel;

    public DeadlineBriefingPresenter(
            DeadlineBriefingViewModel viewModel) {

        this.viewModel = viewModel;
    }

    @Override
    public void prepareSuccessView(
            DeadlineBriefingOutputData outputData) {

        final List<DeadlineBriefingState.Row> rows =
                new ArrayList<>();

        for (DeadlineBriefingOutputData.CalendarEntryData entry
                : outputData.getEntries()) {

            rows.add(new DeadlineBriefingState.Row(
                    entry.id,
                    entry.title,
                    entry.courseCode,
                    entry.dueDate,
                    entry.dueAt,
                    entry.sourceUrl,
                    entry.source,
                    entry.completed,
                    entry.taskId,
                    entry.deadlineId,
                    entry.addedToTodo
            ).withReviewInformation(entry.requiresReview, entry.conflictingDates, entry.sourceIds, entry.sourceUrls));
        }

        final DeadlineBriefingState state =
                new DeadlineBriefingState(
                        rows,
                        outputData.getStartDate(),
                        outputData.getEndDate(),
                        null
                ).withWarnings(outputData.getWarnings());

        viewModel.setState(state);
    }

    @Override
    public void prepareFailView(String errorMessage) {

        final DeadlineBriefingState state =
                new DeadlineBriefingState(
                        List.of(),
                        null,
                        null,
                        errorMessage
                );

        viewModel.setState(state);
    }
}
