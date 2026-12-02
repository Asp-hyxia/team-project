package interface_adapter.saved_resources;

import use_case.saved_resources.SaveResourceOutputBoundary;
import use_case.saved_resources.SaveResourceOutputData;

public final class SaveResourcePresenter
        implements SaveResourceOutputBoundary {

    private final SaveResourceViewModel model;

    public SaveResourcePresenter(SaveResourceViewModel model) {
        this.model = model;
    }

    @Override
    public void present(SaveResourceOutputData output) {
        model.setState(new SaveResourceViewModel.State(
                output.message,
                output.successful,
                output.alreadySaved
        ));
    }
}
