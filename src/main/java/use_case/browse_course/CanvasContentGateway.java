package use_case.browse_course;

import use_case.find_resources.ResourceListing;
import use_case.question_answering.CourseContentGateway;
import use_case.question_answering.CourseQuestionException;
import use_case.question_answering.PdfReferenceGateway;

/** UC3 server-side operations beyond UC2's existing Page contract. */
public interface CanvasContentGateway extends CourseContentGateway, PdfReferenceGateway {
    ResourceListing listContent(long courseId, String parentId) throws CourseQuestionException;
}
