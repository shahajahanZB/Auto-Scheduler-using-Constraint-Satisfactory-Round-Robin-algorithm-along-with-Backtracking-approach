package shaz.scheduler.core.model;

import shaz.scheduler.core.interfaces.*;
import java.time.LocalDate;
import java.time.LocalTime;

public class ScheduleResult {
    private final LocalDate date;
    private final LocalTime startTime;
    private final LocalTime endTime;
    private final SchedulableSubject subject;
    private final SchedulableInstructor instructor;
    private final SchedulableClassroom classroom;
    private final boolean isLunchBreak;
    private final boolean isFreePeriod;

    public ScheduleResult(LocalDate date, LocalTime startTime, LocalTime endTime, 
                          SchedulableSubject subject, SchedulableInstructor instructor, 
                          SchedulableClassroom classroom, boolean isLunchBreak, boolean isFreePeriod) {
        this.date = date;
        this.startTime = startTime;
        this.endTime = endTime;
        this.subject = subject;
        this.instructor = instructor;
        this.classroom = classroom;
        this.isLunchBreak = isLunchBreak;
        this.isFreePeriod = isFreePeriod;
    }

    public LocalDate getDate() {
        return date;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public SchedulableSubject getSubject() {
        return subject;
    }

    public SchedulableInstructor getInstructor() {
        return instructor;
    }

    public SchedulableClassroom getClassroom() {
        return classroom;
    }

    public boolean isLunchBreak() {
        return isLunchBreak;
    }

    public boolean isFreePeriod() {
        return isFreePeriod;
    }

    @Override
    public String toString() {
        if (isLunchBreak) return String.format("[%s %s-%s] LUNCH BREAK", date, startTime, endTime);
        if (isFreePeriod) return String.format("[%s %s-%s] FREE PERIOD", date, startTime, endTime);
        return String.format("[%s %s-%s] Subject: %s | Instructor: %s | Classroom: %s", 
                date, startTime, endTime, subject.getSubjectName(), instructor.getInstructorName(), classroom.getClassroomName());
    }
}
