package use_case.question_answering;

import java.util.List;

public interface CourseQuestionInputBoundary {
    int MAX_REFERENCES = 3;

    void loadCatalog(long courseId);
    void ask(CourseQuestionInputData input);

    /** Counts the distinct defaults and selected references without reading course content. */
    int referenceCount(long courseId, List<String> selectedContentIds);

    /** Matches saved links in the loaded catalog without reading content or sending a question. */
    SavedReferenceSelection selectSavedReferences(long courseId, List<String> selectedContentIds,
            List<SavedReferenceSelection.Source> savedReferences);
}
