package shaz.scheduler.core.interfaces;

public interface SchedulableClassroom {
    /**
     * Unique identifier for the classroom.
     */
    Long getClassroomId();

    /**
     * Human-readable name of the classroom.
     */
    String getClassroomName();

    /**
     * Seating capacity of the classroom.
     */
    int getCapacity();
}
