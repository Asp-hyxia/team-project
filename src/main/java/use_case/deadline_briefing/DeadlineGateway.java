package use_case.deadline_briefing;

import entity.AcademicDeadline;
import java.util.List;

public interface DeadlineGateway {
    /** Lists published assignments with a due date for the connected student, earliest first. */
    List<AcademicDeadline> listAssignmentDeadlines(long courseId) throws DeadlineReadException;
}
