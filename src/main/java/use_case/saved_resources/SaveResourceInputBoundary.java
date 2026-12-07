package use_case.saved_resources;

public interface SaveResourceInputBoundary {
    /**
     * Saves the resource described by the input.
     *
     * @param input the title, link, and course of the resource to save
     */
    void execute(SaveResourceInputData input);
}
