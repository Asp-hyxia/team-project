package use_case.question_answering;

import entity.CourseResource;

/** Optional PDF reader alongside the existing Page-based content gateway. */
public interface PdfReferenceGateway {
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
