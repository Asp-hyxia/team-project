package use_case.saved_resources;

import java.net.URI;
import java.util.Locale;

public final class SaveResourceInteractor implements SaveResourceInputBoundary {
    private final SavedResourceGateway gateway;
    private final SaveResourceOutputBoundary presenter;

    public SaveResourceInteractor(SavedResourceGateway gateway, SaveResourceOutputBoundary presenter) {
        this.gateway = gateway;
        this.presenter = presenter;
    }

    @Override
    public void execute(SaveResourceInputData input) {
        if (!isValid(input)) {
            presenter.present(SaveResourceOutputData.failure("Title and source URL are required."));
            return;
        }
        if (!isHttpsLink(input.getSourceUrl())) {
            presenter.present(SaveResourceOutputData.failure("Only HTTPS Canvas links can be saved."));
            return;
        }
        try {
            SaveResult result = gateway.save(input.getTitle().strip(), canonical(input.getSourceUrl()),
                    input.getCourseId(), input.getCourseName());
            presenter.present(new SaveResourceOutputData(result));
        }
        catch (RuntimeException exception) {
            presenter.present(SaveResourceOutputData.failure("The resource could not be saved."));
        }
    }

    private static boolean isValid(SaveResourceInputData input) {
        return input != null
                && input.getTitle() != null
                && !input.getTitle().isBlank()
                && input.getSourceUrl() != null
                && (input.getCourseId() == null || input.getCourseId() > 0);
    }

    private static boolean isHttpsLink(URI link) {
        return "https".equalsIgnoreCase(link.getScheme())
                && link.getHost() != null
                && link.getUserInfo() == null;
    }

    /** Saved links omit query, fragment, and trailing slashes so the same item is saved once. */
    private static URI canonical(URI link) {
        String path = link.getRawPath();
        while (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        String port = link.getPort() < 0 ? "" : ":" + link.getPort();
        return URI.create("https://" + link.getHost().toLowerCase(Locale.ROOT) + port + path).normalize();
    }
}