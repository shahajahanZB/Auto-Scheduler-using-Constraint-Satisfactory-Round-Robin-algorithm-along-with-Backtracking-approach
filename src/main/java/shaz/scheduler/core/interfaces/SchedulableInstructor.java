package shaz.scheduler.core.interfaces;

import java.util.List;

public interface SchedulableInstructor {
    /**
     * Unique identifier for the instructor.
     */
    Long getInstructorId();

    /**
     * Human-readable name of the instructor.
     */
    String getInstructorName();

    /**
     * List of subject IDs that this instructor is qualified to teach.
     */
    List<Long> getQualifiedSubjectIds();
}
