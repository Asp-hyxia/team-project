package use_case.saved_resources;

public final class RemoveSavedResourceInteractor
        implements RemoveSavedResourceInputBoundary {

    private final SavedResourceGateway gateway;
    private final RemoveSavedResourceOutputBoundary presenter;

    public RemoveSavedResourceInteractor(
            SavedResourceGateway gateway,
            RemoveSavedResourceOutputBoundary presenter) {
        this.gateway = gateway;
        this.presenter = presenter;
    }

    @Override
    public boolean execute(String id) {
        if (id == null || id.isBlank()) {
            presenter.present(new RemoveSavedResourceOutputData(
                    false,
                    "The saved resource ID is required."
            ));
            return false;
        }

        try {
            boolean deleted = gateway.delete(id);

            presenter.present(new RemoveSavedResourceOutputData(
                    deleted,
                    deleted
                            ? "Resource removed."
                            : "The saved resource could not be found."
            ));

            return deleted;
        }
        catch (RuntimeException exception) {
            presenter.present(new RemoveSavedResourceOutputData(
                    false,
                    "The saved resource could not be removed."
            ));
            return false;
        }
    }
}
