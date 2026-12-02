package use_case.academic_analysis;

import entity.Announcement;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

/** Analyzes a single announcement already retrieved by the caller. */
@FunctionalInterface
public interface AnnouncementAnalysis {
    Result analyze(Announcement announcement, ZoneId zone) throws AcademicAnalysisException;

    final class Result {
        public final String summary;
        public final List<Candidate> suggestedTasks;
        public final List<Candidate> deadlineCandidates;

        public Result(String summary, List<Candidate> suggestedTasks, List<Candidate> deadlineCandidates) {
            this.summary = Objects.requireNonNull(summary);
            this.suggestedTasks = List.copyOf(suggestedTasks);
            this.deadlineCandidates = List.copyOf(deadlineCandidates);
        }
    }

    final class Candidate {
        public final String title;
        public final AcademicDueDate due;
        public final String evidence;

        public Candidate(String title, AcademicDueDate due, String evidence) {
            this.title = Objects.requireNonNull(title);
            this.due = due;
            this.evidence = Objects.requireNonNull(evidence);
        }
    }
}
