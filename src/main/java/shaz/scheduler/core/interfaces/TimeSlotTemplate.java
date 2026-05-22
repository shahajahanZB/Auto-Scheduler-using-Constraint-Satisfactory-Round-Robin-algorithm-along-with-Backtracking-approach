package shaz.scheduler.core.interfaces;

import java.time.LocalTime;

public interface TimeSlotTemplate {
    /**
     * Unique identifier for the time slot template.
     */
    Long getSlotId();

    /**
     * Start time of the slot.
     */
    LocalTime getStartTime();

    /**
     * End time of the slot.
     */
    LocalTime getEndTime();

    /**
     * True if this is a mandatory lunch break slot.
     */
    boolean isLunchBreak();
}
