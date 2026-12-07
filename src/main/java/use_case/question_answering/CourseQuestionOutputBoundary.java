package use_case.question_answering;

import java.util.List;

/** Presents the course catalog and the results of a question. */
public interface CourseQuestionOutputBoundary {
    /**
     * Shows references available to the current course and warnings about partial results.
     *
     * @param pages available references
     * @param warnings non-fatal catalog warnings
     */
    void presentCatalog(List<Reference> pages, List<String> warnings);

    /**
     * Appends visible answer text as it arrives.
     *
     * @param delta the next text fragment
     */
    void presentAnswerDelta(String delta);

    /**
     * Shows the completed answer and the sources consulted.
     *
     * @param answer the final answer text
     * @param sources the references read for the answer
     */
    void presentAnswer(String answer, List<Reference> sources);

    /**
     * Reports why the catalog or answer could not be produced.
     *
     * @param code the failure category
     */
    void presentFailure(CourseQuestionException.Code code);

    final class Reference {
        public final String id;
        public final String title;
        public final String url;
        public final List<String> locations;

        public Reference(String id, String title, String url) {
            this(id, title, url, List.of());
        }

        public Reference(String id, String title, String url, List<String> locations) {
            this.id = id;
            this.title = title;
            this.url = url;
            this.locations = List.copyOf(locations);
        }
    }
}
