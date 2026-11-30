package use_case.browse_course;

import entity.CourseResource;
import use_case.find_resources.ResourceListing;
import use_case.question_answering.CourseContentGateway;
import use_case.question_answering.CourseQuestionException;

/** UC3 server-side operations beyond UC2's existing Page contract. */
public interface CanvasContentGateway extends CourseContentGateway {
    ResourceListing listContent(long courseId, String parentId) throws CourseQuestionException;
    Pdf readPdf(long courseId, String contentId) throws CourseQuestionException;

    final class Pdf {
        public final CourseResource resource;
        public final String text;
        private final byte[] bytes;

        public Pdf(CourseResource resource, String text, byte[] bytes) {
            this.resource = resource;
            this.text = text;
            this.bytes = bytes.clone();
        }

        public byte[] bytes() { return bytes.clone(); }
    }
}
