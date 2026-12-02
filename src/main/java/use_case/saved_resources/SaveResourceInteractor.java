package use_case.saved_resources;

public final class SaveResourceInteractor
        implements SaveResourceInputBoundary {

    private final SavedResourceGateway gateway;
    private final SaveResourceOutputBoundary presenter;

    public SaveResourceInteractor(
            SavedResourceGateway gateway,
            SaveResourceOutputBoundary presenter) {
        this.gateway = gateway;
        this.presenter = presenter;
    }

    @Override
    public void execute(SaveResourceInputData input) {
        if (!isValid(input)) {
            presenter.present(
                    SaveResourceOutputData.failure(
                            "Title and source URL are required."
                    )
            );
            return;
        }

        SaveResult result = gateway.save(
                input.getTitle().strip(),
                input.getSourceUrl(),
                input.getCourseId(),
                input.getCourseName()
        );

        presenter.present(new SaveResourceOutputData(result));
    }

    private boolean isValid(SaveResourceInputData input) {
        return input != null
                && input.getTitle() != null
                && !input.getTitle().isBlank()
                && input.getSourceUrl() != null
                && (input.getCourseId() == null
                || input.getCourseId() > 0);
    }
}