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
        }
        else if (!isHttpsLink(input.getSourceUrl())) {
            presenter.present(SaveResourceOutputData.failure("Only HTTPS Canvas links can be saved."));
        }
        else {
            try {
                final String title = input.getTitle().strip();
                final URI link = canonical(input.getSourceUrl());
                final SaveResult result = gateway.save(title, link, input.getCourseId(), input.getCourseName());
                presenter.present(new SaveResourceOutputData(result));
            }
            catch (RuntimeException exception) {
                presenter.present(SaveResourceOutputData.failure("The resource could not be saved."));
            }
        }
    }

    private static boolean isValid(SaveResourceInputData input) {
        return input != null
            && input.getTitle() != null
            && !input
            .getTitle()
            .isBlank()
            && input.getSourceUrl() != null
            && (input.getCourseId() == null || input.getCourseId() > 0);
    }

    private static boolean isHttpsLink(URI link) {
        return "https".equalsIgnoreCase(link.getScheme())
            && link.getHost() != null
            && link.getUserInfo() == null;
    }

    /**
     * Saved links omit query, fragment, and trailing slashes so the same item is saved once.
     *
     * @param link the HTTPS link to clean up
     * @return the link without query, fragment, or trailing slashes
     */
    private static URI canonical(URI link) {
        String path = link.getRawPath();
        while (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        final String port;
        if (link.getPort() < 0) {
            port = "";
        }
        else {
            port = ":" + link.getPort();
        }
        return URI
            .create("https://" + link
                .getHost()
                .toLowerCase(Locale.ROOT) + port + path)
            .normalize();
    }
}
