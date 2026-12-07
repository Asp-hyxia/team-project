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
    public void execute(String id) {
        if (id == null || id.isBlank()) {
            presenter.present(new RemoveSavedResourceOutputData(id, false, "The saved resource ID is required."));
        }
        else {
            try {
                final boolean deleted = gateway.delete(id);
                final String message;
                if (deleted) {
                    message = "Resource removed.";
                }
                else {
                    message = "The saved resource could not be found.";
                }
                presenter.present(new RemoveSavedResourceOutputData(id, deleted, message));
            }
            catch (RuntimeException exception) {
                presenter.present(new RemoveSavedResourceOutputData(id, false,
                    "The saved resource could not be removed."));
            }
        }
    }
}
