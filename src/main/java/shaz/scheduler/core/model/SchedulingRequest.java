package shaz.scheduler.core.model;

import shaz.scheduler.core.interfaces.*;
import java.time.LocalDate;
import java.util.List;

public class SchedulingRequest {
    private final int batchStrength;
    private final List<LocalDate> workingDates;
    private final List<TimeSlotTemplate> timeSlots;
    private final List<SchedulableSubject> subjects;
    private final List<SchedulableInstructor> instructors;
    private final List<SchedulableClassroom> classrooms;
    private final ResourceAvailabilityProvider availabilityProvider;

    public SchedulingRequest(int batchStrength, List<LocalDate> workingDates, 
                             List<TimeSlotTemplate> timeSlots, List<SchedulableSubject> subjects, 
                             List<SchedulableInstructor> instructors, List<SchedulableClassroom> classrooms, 
                             ResourceAvailabilityProvider availabilityProvider) {
        this.batchStrength = batchStrength;
        this.workingDates = workingDates;
        this.timeSlots = timeSlots;
        this.subjects = subjects;
        this.instructors = instructors;
        this.classrooms = classrooms;
        this.availabilityProvider = availabilityProvider;
    }

    public int getBatchStrength() {
        return batchStrength;
    }

    public List<LocalDate> getWorkingDates() {
        return workingDates;
    }

    public List<TimeSlotTemplate> getTimeSlots() {
        return timeSlots;
    }

    public List<SchedulableSubject> getSubjects() {
        return subjects;
    }

    public List<SchedulableInstructor> getInstructors() {
        return instructors;
    }

    public List<SchedulableClassroom> getClassrooms() {
        return classrooms;
    }

    public ResourceAvailabilityProvider getAvailabilityProvider() {
        return availabilityProvider;
    }
}
