package use_case.question_answering;

import java.util.List;

public interface CourseQuestionInputBoundary {
    int MAX_REFERENCES = 3;

    /**
     * Lists the authorized references for a course.
     *
     * @param courseId the open Canvas course
     */
    void loadCatalog(long courseId);

    /**
     * Answers a question using course references and the current conversation.
     *
     * @param input the course, question, and selected reference IDs
     */
    void ask(CourseQuestionInputData input);

    /**
     * Counts the distinct defaults and selected references.
     *
     * @param courseId the open Canvas course
     * @param selectedContentIds the user's current selections
     * @return the combined number of distinct references
     */
    int referenceCount(long courseId, List<String> selectedContentIds);

    /**
     * Matches saved links in the loaded catalog.
     *
     * @param courseId the open Canvas course
     * @param selectedContentIds the user's current selections
     * @param savedReferences the links the user selected from Saved
     * @return matches, rejected links, and whether the reference limit was exceeded
     */
    SavedReferenceSelection selectSavedReferences(long courseId, List<String> selectedContentIds,
            List<SavedReferenceSelection.Source> savedReferences);
}
