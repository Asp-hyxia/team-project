package use_case.question_answering;

import entity.CourseResource;

/** Optional PDF reader alongside the existing Page-based content gateway. */
public interface PdfReferenceGateway {
    /**
     * Reads an authorized whole PDF.
     *
     * @param courseId the Canvas course
     * @param contentId the file identifier from the catalog
     * @return the PDF metadata, extracted text, and bytes
     * @throws CourseQuestionException if the PDF cannot be read
     */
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

        /**
         * Returns a copy of the original PDF data.
         *
         * @return the PDF bytes as a new array
         */
        public byte[] bytes() {
            return bytes.clone();
        }
    }
}
