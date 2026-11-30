package use_case.question_answering;

import java.util.List;

public interface CourseQuestionOutputBoundary {
    void presentCatalog(List<Reference> pages, List<String> warnings);
    void presentAnswerDelta(String delta);
    void presentAnswer(String answer, List<Reference> sources);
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
