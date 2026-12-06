package use_case.browse_course;

import use_case.find_resources.ResourceListing;
import use_case.question_answering.CourseContentGateway;
import use_case.question_answering.CourseQuestionException;
import use_case.question_answering.PdfReferenceGateway;

/** UC3 server-side operations beyond UC2's existing Page contract. */
public interface CanvasContentGateway extends CourseContentGateway, PdfReferenceGateway {
    /**
     * Lists course content metadata under the selected catalog branch.
     *
     * @param courseId Canvas course ID
     * @param parentId selected catalog branch ID
     * @return available metadata and coverage warnings
     * @throws CourseQuestionException if the requested Canvas data cannot be read
     */
    ResourceListing listContent(long courseId, String parentId) throws CourseQuestionException;
}
