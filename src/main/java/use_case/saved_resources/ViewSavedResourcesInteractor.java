package use_case.saved_resources;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import entity.SavedResource;

/**
 * Lists saved resources whose titles match the query, ordered by course and then title.
 */
public final class ViewSavedResourcesInteractor implements ViewSavedResourcesInputBoundary {
    private static final Comparator<SavedResource> ORDER = Comparator
        .comparing(ViewSavedResourcesInteractor::isUnknownCourse)
        .thenComparing(resource -> resource.getCourseName().toLowerCase(Locale.ROOT))
        .thenComparing(resource -> resource.getTitle().toLowerCase(Locale.ROOT));

    private final SavedResourceGateway gateway;
    private final ViewSavedResourcesOutputBoundary presenter;

    public ViewSavedResourcesInteractor(SavedResourceGateway gateway, ViewSavedResourcesOutputBoundary presenter) {
        this.gateway = gateway;
        this.presenter = presenter;
    }

    @Override
    public void execute(ViewSavedResourcesInputData input) {
        presenter.present(load(queryOf(input)));
    }

    private ViewSavedResourcesOutputData load(String query) {
        List<SavedResource> all = null;
        ViewSavedResourcesOutputData output = null;
        try {
            all = gateway.findAll();
        }
        catch (IllegalStateException storageFailure) {
            output = ViewSavedResourcesOutputData.failure(storageFailure.getMessage());
        }
        catch (RuntimeException exception) {
            output = ViewSavedResourcesOutputData.failure(null);
        }
        if (output == null) {
            output = matching(all, query);
        }
        return output;
    }

    private static ViewSavedResourcesOutputData matching(List<SavedResource> all, String query) {
        final String needle = query.toLowerCase(Locale.ROOT);
        final List<SavedResource> matches = new ArrayList<>();
        for (SavedResource resource : all) {
            if (resource.getTitle().toLowerCase(Locale.ROOT).contains(needle)) {
                matches.add(resource);
            }
        }
        matches.sort(ORDER);

        final List<SavedResourceItem> items = new ArrayList<>();
        for (SavedResource resource : matches) {
            items.add(toItem(resource));
        }
        return new ViewSavedResourcesOutputData(items, true, message(all.size(), matches.size(), query));
    }

    private static String queryOf(ViewSavedResourcesInputData input) {
        String query = "";
        if (input != null) {
            query = input.getQuery();
        }
        return query;
    }

    private static boolean isUnknownCourse(SavedResource resource) {
        return SavedResource.UNKNOWN_COURSE.equals(resource.getCourseName());
    }

    private static SavedResourceItem toItem(SavedResource resource) {
        return new SavedResourceItem(resource.getId(), resource.getTitle(), resource.getSourceUrl(),
            resource.getCourseId(), resource.getCourseName(), resource.getNote());
    }

    private static String message(int total, int matched, String query) {
        final String result;
        if (total == 0) {
            result = "No saved resources yet.";
        }
        else if (query.isEmpty()) {
            result = "Saved resources: " + total + ".";
        }
        else if (matched == 0) {
            result = "No saved titles match \"" + query + "\".";
        }
        else {
            result = matched + " of " + total + " saved resources match \"" + query + "\".";
        }
        return result;
    }
}
