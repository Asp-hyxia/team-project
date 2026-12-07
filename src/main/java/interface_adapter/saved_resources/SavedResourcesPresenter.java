package interface_adapter.saved_resources;

import java.util.List;
import java.util.stream.Collectors;

import use_case.saved_resources.RemoveSavedResourceOutputBoundary;
import use_case.saved_resources.RemoveSavedResourceOutputData;
import use_case.saved_resources.SavedResourceItem;
import use_case.saved_resources.UpdateSavedNoteOutputBoundary;
import use_case.saved_resources.UpdateSavedNoteOutputData;
import use_case.saved_resources.ViewSavedResourcesOutputBoundary;
import use_case.saved_resources.ViewSavedResourcesOutputData;

/**
 * Turns UC4 Saved view use case results into view model state.
 */
public final class SavedResourcesPresenter implements ViewSavedResourcesOutputBoundary,
    RemoveSavedResourceOutputBoundary, UpdateSavedNoteOutputBoundary {
    private final SavedResourcesViewModel model;

    public SavedResourcesPresenter(SavedResourcesViewModel model) {
        this.model = model;
    }

    public void searchRejected() {
        present(ViewSavedResourcesOutputData.failure("Saved resources could not be loaded."));
    }

    public void removeRejected(String id) {
        present(new RemoveSavedResourceOutputData(id, false, "The saved resource could not be removed."));
    }

    public void noteRejected(String id) {
        present(UpdateSavedNoteOutputData.failure(id, "The note could not be saved."));
    }

    @Override
    public void present(ViewSavedResourcesOutputData output) {
        // Keep the last list visible when loading fails.
        List<SavedResourceViewData> resources = model.getState().getResources();
        if (output.isSuccessful()) {
            resources = output.getResources().stream()
                .map(SavedResourcesPresenter::toViewData)
                .collect(Collectors.toList());
        }
        model.setState(new SavedResourcesViewModel.State(resources, output.isSuccessful(), output.getMessage()));
    }

    @Override
    public void present(RemoveSavedResourceOutputData output) {
        List<SavedResourceViewData> resources = model.getState().getResources();
        if (output.isSuccessful()) {
            resources = resources.stream()
                .filter(item -> !item.getId().equals(output.getId()))
                .collect(Collectors.toList());
        }
        model.setState(new SavedResourcesViewModel.State(resources, output.isSuccessful(), output.getMessage()));
    }

    @Override
    public void present(UpdateSavedNoteOutputData output) {
        List<SavedResourceViewData> resources = model.getState().getResources();
        if (output.isSuccessful()) {
            resources = resources.stream()
                .map(item -> applyNote(item, output))
                .collect(Collectors.toList());
        }
        model.setState(new SavedResourcesViewModel.State(resources, output.isSuccessful(), output.getMessage()));
    }

    private static SavedResourceViewData applyNote(SavedResourceViewData item, UpdateSavedNoteOutputData output) {
        SavedResourceViewData result = item;
        if (item.getId().equals(output.getId())) {
            result = item.withNote(output.getNote());
        }
        return result;
    }

    private static SavedResourceViewData toViewData(SavedResourceItem item) {
        return new SavedResourceViewData(item.getId(), item.getTitle(), item.getSourceUrl(),
            item.getCourseId(), item.getCourseName(), item.getNote());
    }
}
