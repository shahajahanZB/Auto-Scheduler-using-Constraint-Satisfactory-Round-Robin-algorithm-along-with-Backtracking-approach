package shaz.scheduler.core.interfaces;

import java.time.LocalDate;
import java.time.LocalTime;

public interface ResourceAvailabilityProvider {
    /**
     * Checks if the instructor is available (not booked elsewhere) at the given date/time.
     */
    boolean isInstructorAvailable(Long instructorId, LocalDate date, LocalTime startTime, LocalTime endTime);

    /**
     * Checks if the classroom is available (not booked elsewhere) at the given date/time.
     */
    boolean isClassroomAvailable(Long classroomId, LocalDate date, LocalTime startTime, LocalTime endTime);
}
