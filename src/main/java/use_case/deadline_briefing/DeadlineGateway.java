package use_case.deadline_briefing;

import java.util.List;

import entity.AcademicDeadline;

public interface DeadlineGateway {
    /** Lists published assignments with a due date for the connected student, earliest first. */
    List<AcademicDeadline> listAssignmentDeadlines(long courseId) throws DeadlineReadException;
}
