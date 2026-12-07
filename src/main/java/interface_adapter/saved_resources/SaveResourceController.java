package interface_adapter.saved_resources;

import java.net.URI;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import use_case.saved_resources.SaveResourceInputBoundary;
import use_case.saved_resources.SaveResourceInputData;
import java.util.function.Consumer;


/**
 * Converts UI values into Save Resource input data and schedules the use case.
 */
public final class SaveResourceController {
    private final SaveResourceInputBoundary interactor;
    private final Executor worker;
    private final Consumer<String> onFailure;

    public SaveResourceController(
        SaveResourceInputBoundary interactor,
        Executor worker,
        Consumer<String> onFailure) {
        this.interactor = interactor;
        this.worker = worker;
        this.onFailure = onFailure;
    }

    /**
     * Saves a resource in the background.
     *
     * @param title the resource title
     * @param sourceUrl the resource link as text
     * @param courseId the course ID, or null when not known
     * @param courseName the course name
     */
    public void save(String title, String sourceUrl, Long courseId, String courseName) {
        try {
            worker.execute(() -> saveNow(title, sourceUrl, courseId, courseName));
        }
        catch (RejectedExecutionException exception) {
            onFailure.accept("The resource could not be saved.");
        }
    }

    private void saveNow(String title, String sourceUrl, Long courseId, String courseName) {
        try {
            if (sourceUrl == null) {
                onFailure.accept("The resource URL is required.");
            }
            else {
                final URI url = URI.create(sourceUrl);
                interactor.execute(new SaveResourceInputData(title, url, courseId, courseName));
            }
        }
        catch (IllegalArgumentException exception) {
            onFailure.accept("The resource URL is invalid.");
        }
        catch (RuntimeException exception) {
            onFailure.accept("The resource could not be saved.");
        }
    }
}
