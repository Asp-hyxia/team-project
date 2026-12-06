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

public final class SavedResourcesPresenter implements ViewSavedResourcesOutputBoundary,
        RemoveSavedResourceOutputBoundary, UpdateSavedNoteOutputBoundary {
    private final SavedResourcesViewModel model;

    public SavedResourcesPresenter(SavedResourcesViewModel model) {
        this.model = model;
    }

    @Override
    public void present(ViewSavedResourcesOutputData output) {
        List<SavedResourceViewData> resources = output.isSuccessful()
                ? output.getResources().stream().map(SavedResourcesPresenter::toViewData).collect(Collectors.toList())
                : model.getState().resources;     // keep the last list visible on a load failure
        model.setState(new SavedResourcesViewModel.State(resources, output.isSuccessful(), output.getMessage()));
    }

    @Override
    public void present(RemoveSavedResourceOutputData output) {
        List<SavedResourceViewData> resources = model.getState().resources;
        if (output.isSuccessful()) {
            resources = resources.stream()
                    .filter(item -> !item.getId().equals(output.getId()))
                    .collect(Collectors.toList());
        }
        model.setState(new SavedResourcesViewModel.State(resources, output.isSuccessful(), output.getMessage()));
    }

    @Override
    public void present(UpdateSavedNoteOutputData output) {
        List<SavedResourceViewData> resources = model.getState().resources;
        if (output.isSuccessful()) {
            resources = resources.stream()
                    .map(item -> item.getId().equals(output.getId()) ? item.withNote(output.getNote()) : item)
                    .collect(Collectors.toList());
        }
        model.setState(new SavedResourcesViewModel.State(resources, output.isSuccessful(), output.getMessage()));
    }

    private static SavedResourceViewData toViewData(SavedResourceItem item) {
        return new SavedResourceViewData(item.getId(), item.getTitle(), item.getSourceUrl(),
                item.getCourseId(), item.getCourseName(), item.getNote());
    }
}
