package shaz.scheduler.core.interfaces;

public interface SchedulableSubject {
    /**
     * Unique identifier for the subject.
     */
    Long getSubjectId();

    /**
     * Human-readable name of the subject.
     */
    String getSubjectName();

    /**
     * The remaining duration in minutes that needs to be scheduled.
     */
    long getRemainingMinutes();
}
