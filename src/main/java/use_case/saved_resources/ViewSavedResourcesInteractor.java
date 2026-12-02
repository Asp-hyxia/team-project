package use_case.saved_resources;

import entity.SavedResource;
import java.util.List;

public final class ViewSavedResourcesInteractor
        implements ViewSavedResourcesInputBoundary {

    private final SavedResourceGateway gateway;
    private final ViewSavedResourcesOutputBoundary presenter;

    public ViewSavedResourcesInteractor(
            SavedResourceGateway gateway,
            ViewSavedResourcesOutputBoundary presenter) {
        this.gateway = gateway;
        this.presenter = presenter;
    }

    @Override
    public void execute() {
        try {
            List<SavedResource> resources = gateway.findAll();

            presenter.present(new ViewSavedResourcesOutputData(
                    resources,
                    true,
                    resources.isEmpty()
                            ? "No saved resources."
                            : "Saved resources loaded."
            ));
        }
        catch (RuntimeException exception) {
            presenter.present(
                    ViewSavedResourcesOutputData.failure(
                            "Saved resources could not be loaded."
                    )
            );
        }
    }
}
