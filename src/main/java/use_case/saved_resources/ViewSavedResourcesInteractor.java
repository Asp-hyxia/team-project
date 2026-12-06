package use_case.saved_resources;

import entity.SavedResource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Lists saved resources whose titles match the query, ordered by course and then title. */
public final class ViewSavedResourcesInteractor implements ViewSavedResourcesInputBoundary {
    private static final Comparator<SavedResource> ORDER =
            Comparator.comparing((SavedResource r) -> SavedResource.UNKNOWN_COURSE.equals(r.getCourseName()))
                    .thenComparing(r -> r.getCourseName().toLowerCase(Locale.ROOT))
                    .thenComparing(r -> r.getTitle().toLowerCase(Locale.ROOT));

    private final SavedResourceGateway gateway;
    private final ViewSavedResourcesOutputBoundary presenter;

    public ViewSavedResourcesInteractor(SavedResourceGateway gateway, ViewSavedResourcesOutputBoundary presenter) {
        this.gateway = gateway;
        this.presenter = presenter;
    }

    @Override
    public void execute(ViewSavedResourcesInputData input) {
        String query = input == null ? "" : input.getQuery();
        List<SavedResource> all;
        try {
            all = gateway.findAll();
        }
        catch (IllegalStateException storageFailure) {
            presenter.present(ViewSavedResourcesOutputData.failure(storageFailure.getMessage()));
            return;
        }
        catch (RuntimeException exception) {
            presenter.present(ViewSavedResourcesOutputData.failure(null));
            return;
        }

        String needle = query.toLowerCase(Locale.ROOT);
        List<SavedResource> matches = new ArrayList<>();
        for (SavedResource resource : all) {
            if (resource.getTitle().toLowerCase(Locale.ROOT).contains(needle)) {
                matches.add(resource);
            }
        }
        matches.sort(ORDER);

        List<SavedResourceItem> items = new ArrayList<>();
        for (SavedResource resource : matches) {
            items.add(toItem(resource));
        }
        presenter.present(new ViewSavedResourcesOutputData(items, true, message(all.size(), matches.size(), query)));
    }

    private static SavedResourceItem toItem(SavedResource resource) {
        return new SavedResourceItem(resource.getId(), resource.getTitle(), resource.getSourceUrl(),
                resource.getCourseId(), resource.getCourseName(), resource.getNote());
    }

    private static String message(int total, int matched, String query) {
        if (total == 0) {
            return "No saved resources yet.";
        }
        if (query.isEmpty()) {
            return "Saved resources: " + total + ".";
        }
        if (matched == 0) {
            return "No saved titles match \"" + query + "\".";
        }
        return matched + " of " + total + " saved resources match \"" + query + "\".";
    }
}