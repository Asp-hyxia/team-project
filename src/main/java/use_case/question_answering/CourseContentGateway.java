package use_case.question_answering;

import java.util.Objects;

import entity.CourseResource;
import use_case.find_resources.ResourceListing;

/** Read-only course content contract used by UC2. */
public interface CourseContentGateway {
    /**
     * Lists metadata that the current user may access.
     *
     * @param courseId the Canvas course
     * @return the course resources and any retrieval warnings
     * @throws CourseQuestionException if the catalog cannot be retrieved
     */
    ResourceListing listContent(long courseId) throws CourseQuestionException;

    /**
     * Reads an authorized whole Page.
     *
     * @param courseId the Canvas course
     * @param contentId the Page identifier from the catalog
     * @return the Page metadata and text
     * @throws CourseQuestionException if the Page cannot be read
     */
    Page readContent(long courseId, String contentId) throws CourseQuestionException;

    final class Page {
        public final CourseResource resource;
        public final String text;

        public Page(CourseResource resource, String text) {
            this.resource = Objects.requireNonNull(resource);
            this.text = Objects.requireNonNull(text);
        }
    }
}
