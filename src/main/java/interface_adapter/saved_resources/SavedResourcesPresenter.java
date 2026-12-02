package interface_adapter.saved_resources;

import use_case.saved_resources.RemoveSavedResourceOutputBoundary;
import use_case.saved_resources.RemoveSavedResourceOutputData;
import use_case.saved_resources.ViewSavedResourcesOutputBoundary;
import use_case.saved_resources.ViewSavedResourcesOutputData;
import java.util.List;
import java.util.stream.Collectors;

public final class SavedResourcesPresenter
        implements ViewSavedResourcesOutputBoundary,
        RemoveSavedResourceOutputBoundary {

    private final SavedResourcesViewModel model;

    public SavedResourcesPresenter(SavedResourcesViewModel model) {
        this.model = model;
    }

    @Override
    public void present(ViewSavedResourcesOutputData output) {
        List<SavedResourceViewData> resources =
                output.getResources()
                        .stream()
                        .map(resource -> new SavedResourceViewData(
                                resource.getId(),
                                resource.getTitle(),
                                resource.getSourceUrl(),
                                resource.getCourseName(),
                                resource.getNote()
                        ))
                        .collect(Collectors.toList());

        model.setState(new SavedResourcesViewModel.State(
                resources,
                output.isSuccessful(),
                output.getMessage()
        ));
    }

    @Override
    public void present(RemoveSavedResourceOutputData output) {
        SavedResourcesViewModel.State current = model.getState();

        model.setState(new SavedResourcesViewModel.State(
                current.resources,
                output.isSuccessful(),
                output.getMessage()
        ));
    }
}
