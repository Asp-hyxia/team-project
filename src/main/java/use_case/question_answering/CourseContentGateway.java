package use_case.question_answering;

import entity.CourseResource;
import java.util.Objects;
import use_case.find_resources.ResourceListing;

/** Read-only course content contract used by UC2. */
public interface CourseContentGateway {
    ResourceListing listContent(long courseId) throws CourseQuestionException;

    default ResourceListing listContent(long courseId, String parentId) throws CourseQuestionException {
        if (parentId == null) { return listContent(courseId); }
        throw new CourseQuestionException(CourseQuestionException.Code.INVALID_INPUT);
    }

    /** Returns the authorized whole Page or PDF for the requested course and resource ID. */
    Page readContent(long courseId, String contentId) throws CourseQuestionException;

    final class Page {
        public final CourseResource resource;
        public final String text;
        private final byte[] pdf;

        public Page(CourseResource resource, String text) {
            this(resource, text, null);
        }

        public Page(CourseResource resource, String text, byte[] pdf) {
            this.resource = Objects.requireNonNull(resource);
            this.text = Objects.requireNonNull(text);
            this.pdf = pdf == null ? null : pdf.clone();
        }

        public byte[] pdf() { return pdf == null ? null : pdf.clone(); }
    }
}
