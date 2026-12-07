package use_case.deadline_briefing;

import java.net.URI;
import java.util.List;

import use_case.academic_analysis.CalendarGeneration;

public interface CalendarSourceGateway {

    List<SourceRecord> listSyllabusSources(long courseId)
            throws DeadlineReadException;

    List<SourceRecord> listCanvasTodoSources(long courseId)
            throws DeadlineReadException;

    final class SourceRecord {

        private final CalendarGeneration.Source source;
        private final URI sourceUrl;

        public SourceRecord(
                CalendarGeneration.Source source,
                URI sourceUrl) {
            this.source = source;
            this.sourceUrl = sourceUrl;
        }

        public CalendarGeneration.Source getSource() {
            return source;
        }

        public URI getSourceUrl() {
            return sourceUrl;
        }
    }
}