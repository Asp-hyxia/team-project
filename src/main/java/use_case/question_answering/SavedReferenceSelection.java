package use_case.question_answering;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Result of matching saved links against the open course's reference catalog. */
public final class SavedReferenceSelection {
    public final List<String> referenceIds;
    public final Map<URI, Issue> rejected;
    public final boolean overLimit;

    SavedReferenceSelection(List<String> referenceIds, Map<URI, Issue> rejected, boolean overLimit) {
        this.referenceIds = List.copyOf(referenceIds);
        this.rejected = Map.copyOf(rejected);
        this.overLimit = overLimit;
    }

    public enum Issue {
        DIFFERENT_COURSE, UNAVAILABLE
    }

    public static final class Source {
        public final URI url;
        public final Long courseId;

        public Source(URI url, Long courseId) {
            this.url = Objects.requireNonNull(url);
            this.courseId = courseId;
        }
    }
}
