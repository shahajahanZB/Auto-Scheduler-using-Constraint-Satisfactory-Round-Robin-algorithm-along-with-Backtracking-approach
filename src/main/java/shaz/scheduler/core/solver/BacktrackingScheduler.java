package shaz.scheduler.core.solver;

import shaz.scheduler.core.interfaces.*;
import shaz.scheduler.core.model.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

public class BacktrackingScheduler {

    private static final long TIMEOUT_MS = 5000; // 5 seconds timeout for safety

    // Solver state variables
    private List<SlotInstance> slotsToSchedule;
    private List<SchedulableSubject> subjects;
    private List<SchedulableInstructor> instructors;
    private List<SchedulableClassroom> classrooms;
    private ResourceAvailabilityProvider availabilityProvider;
    private int batchStrength;

    private Map<Long, Long> remainingSubjectMinutes;
    private List<ScheduleResult> currentAssignment;
    private long startTime;

    // Best-effort tracking
    private List<ScheduleResult> bestAssignment;
    private long maxScheduledMinutes;
    private List<String> diagnosticErrors;

    public SchedulingResponse solve(SchedulingRequest request) {
        this.startTime = System.currentTimeMillis();
        this.batchStrength = request.getBatchStrength();
        this.availabilityProvider = request.getAvailabilityProvider();
        this.diagnosticErrors = new ArrayList<>();

        // 1. Initialize subjects and their remaining minutes
        this.subjects = new ArrayList<>(request.getSubjects());
        this.remainingSubjectMinutes = new HashMap<>();
        for (SchedulableSubject subject : subjects) {
            remainingSubjectMinutes.put(subject.getSubjectId(), Math.max(0L, subject.getRemainingMinutes()));
        }

        // 2. Filter and sort classrooms by capacity
        this.classrooms = request.getClassrooms().stream()
                .filter(c -> c.getCapacity() >= batchStrength)
                .sorted(Comparator.comparingInt(SchedulableClassroom::getCapacity))
                .collect(Collectors.toList());

        if (classrooms.isEmpty()) {
            return new SchedulingResponse(false, "No classrooms available with sufficient capacity for batch strength " + batchStrength, 
                     Collections.emptyList(), List.of("No classroom capacity matches batch strength of " + batchStrength));
        }

        this.instructors = new ArrayList<>(request.getInstructors());

        // 3. Flatten working dates and timeslots into chronologically ordered slot instances
        this.slotsToSchedule = new ArrayList<>();
        List<LocalDate> sortedDates = request.getWorkingDates().stream().sorted().toList();
        List<TimeSlotTemplate> sortedTemplates = request.getTimeSlots().stream()
                .sorted(Comparator.comparing(TimeSlotTemplate::getStartTime))
                .toList();

        for (LocalDate date : sortedDates) {
            for (TimeSlotTemplate template : sortedTemplates) {
                slotsToSchedule.add(new SlotInstance(date, template));
            }
        }

        this.currentAssignment = new ArrayList<>();
        this.bestAssignment = new ArrayList<>();
        this.maxScheduledMinutes = -1;

        // 4. Run Backtracking
        boolean perfectSolutionFound = backtrack(0);

        // 5. Construct response
        List<ScheduleResult> finalSchedules = perfectSolutionFound ? new ArrayList<>(currentAssignment) : new ArrayList<>(bestAssignment);
        
        // Sort final schedules chronologically
        finalSchedules.sort(Comparator.comparing(ScheduleResult::getDate)
                .thenComparing(ScheduleResult::getStartTime));

        long totalScheduled = calculateTotalScheduledMinutes(finalSchedules);
        long totalRequested = subjects.stream().mapToLong(SchedulableSubject::getRemainingMinutes).sum();

        boolean isSuccess = perfectSolutionFound || (totalScheduled > 0);
        String message;
        if (perfectSolutionFound) {
            message = "Perfect schedule created successfully! All subject requirements are fully satisfied.";
        } else if (totalScheduled > 0) {
            message = String.format("Scheduled %d/%d minutes. Could not fully satisfy all subjects due to resource/availability constraints.", 
                    totalScheduled, totalRequested);
        } else {
            message = "Failed to schedule any classes. Please check resource availability and working hour configurations.";
        }

        return new SchedulingResponse(isSuccess, message, finalSchedules, diagnosticErrors);
    }

    private boolean backtrack(int slotIndex) {
        // Timeout check
        if (System.currentTimeMillis() - startTime > TIMEOUT_MS) {
            diagnosticErrors.add("Scheduling search timed out after " + TIMEOUT_MS + "ms. Returning best candidate found.");
            return false;
        }

        // Base case 1: All subject requirements satisfied
        if (allSubjectsSatisfied()) {
            // Fill any remaining slots as free periods
            for (int i = slotIndex; i < slotsToSchedule.size(); i++) {
                SlotInstance slot = slotsToSchedule.get(i);
                currentAssignment.add(new ScheduleResult(
                        slot.date, slot.template.getStartTime(), slot.template.getEndTime(),
                        null, null, null, slot.template.isLunchBreak(), !slot.template.isLunchBreak()
                ));
            }
            trackBestAssignment();
            return true;
        }

        // Base case 2: All slots processed
        if (slotIndex >= slotsToSchedule.size()) {
            trackBestAssignment();
            return allSubjectsSatisfied();
        }

        SlotInstance currentSlot = slotsToSchedule.get(slotIndex);

        // Handle mandatory lunch breaks automatically
        if (currentSlot.template.isLunchBreak()) {
            currentAssignment.add(new ScheduleResult(
                    currentSlot.date, currentSlot.template.getStartTime(), currentSlot.template.getEndTime(),
                    null, null, null, true, false
            ));
            boolean success = backtrack(slotIndex + 1);
            if (success) return true;
            
            // Backtrack lunch break
            currentAssignment.remove(currentAssignment.size() - 1);
            return false;
        }

        long slotDurationMinutes = Duration.between(currentSlot.template.getStartTime(), currentSlot.template.getEndTime()).toMinutes();

        // Heuristic: Get list of subjects that still need scheduling, sorted by remaining minutes descending (MRV)
        List<SchedulableSubject> activeSubjects = subjects.stream()
                .filter(s -> remainingSubjectMinutes.get(s.getSubjectId()) > 0)
                .sorted((s1, s2) -> Long.compare(remainingSubjectMinutes.get(s2.getSubjectId()), remainingSubjectMinutes.get(s1.getSubjectId())))
                .toList();

        // Try to schedule each eligible subject
        for (SchedulableSubject subject : activeSubjects) {
            
            // Find qualified instructors
            List<SchedulableInstructor> qualifiedInstructors = instructors.stream()
                    .filter(inst -> inst.getQualifiedSubjectIds().contains(subject.getSubjectId()))
                    .collect(Collectors.toList());

            if (qualifiedInstructors.isEmpty()) {
                String error = "No qualified instructors found in database for subject: " + subject.getSubjectName();
                if (!diagnosticErrors.contains(error)) diagnosticErrors.add(error);
                continue;
            }

            // Shuffle or rotate instructors to distribute load fairly
            Collections.shuffle(qualifiedInstructors);

            for (SchedulableInstructor instructor : qualifiedInstructors) {
                // Check if instructor is dynamically available (e.g. not teaching another class in another batch)
                if (!availabilityProvider.isInstructorAvailable(instructor.getInstructorId(), currentSlot.date, 
                        currentSlot.template.getStartTime(), currentSlot.template.getEndTime())) {
                    continue;
                }

                // Check internal current assignment for this run (to prevent self-overlap within the same batch in this recursion)
                if (isInstructorAssignedInCurrentAssignment(instructor.getInstructorId(), currentSlot.date, 
                        currentSlot.template.getStartTime(), currentSlot.template.getEndTime())) {
                    continue;
                }

                // Try available classrooms
                for (SchedulableClassroom classroom : classrooms) {
                    // Check if classroom is dynamically available
                    if (!availabilityProvider.isClassroomAvailable(classroom.getClassroomId(), currentSlot.date, 
                            currentSlot.template.getStartTime(), currentSlot.template.getEndTime())) {
                        continue;
                    }

                    // Check internal current assignment for classroom overlap
                    if (isClassroomAssignedInCurrentAssignment(classroom.getClassroomId(), currentSlot.date, 
                            currentSlot.template.getStartTime(), currentSlot.template.getEndTime())) {
                        continue;
                    }

                    // ====== ASSIGN RESOURCE (PROVISIONAL) ======
                    long oldRemaining = remainingSubjectMinutes.get(subject.getSubjectId());
                    remainingSubjectMinutes.put(subject.getSubjectId(), Math.max(0, oldRemaining - slotDurationMinutes));
                    
                    ScheduleResult scheduleEntry = new ScheduleResult(
                            currentSlot.date, currentSlot.template.getStartTime(), currentSlot.template.getEndTime(),
                            subject, instructor, classroom, false, false
                    );
                    currentAssignment.add(scheduleEntry);

                    // Recursive Step
                    boolean success = backtrack(slotIndex + 1);
                    if (success) return true;

                    // ====== BACKTRACK ======
                    currentAssignment.remove(currentAssignment.size() - 1);
                    remainingSubjectMinutes.put(subject.getSubjectId(), oldRemaining);
                }
            }
        }

        // Fallback: Try leaving this slot as a free period (last resort if we can't schedule any class)
        currentAssignment.add(new ScheduleResult(
                currentSlot.date, currentSlot.template.getStartTime(), currentSlot.template.getEndTime(),
                null, null, null, false, true
        ));
        
        boolean fallbackSuccess = backtrack(slotIndex + 1);
        if (fallbackSuccess) return true;

        // Backtrack the free period
        currentAssignment.remove(currentAssignment.size() - 1);

        return false;
    }

    private boolean allSubjectsSatisfied() {
        return remainingSubjectMinutes.values().stream().allMatch(rem -> rem <= 0);
    }

    private void trackBestAssignment() {
        long currentMinutes = calculateTotalScheduledMinutes(currentAssignment);
        if (currentMinutes > maxScheduledMinutes) {
            maxScheduledMinutes = currentMinutes;
            bestAssignment = new ArrayList<>(currentAssignment);
        }
    }

    private long calculateTotalScheduledMinutes(List<ScheduleResult> assignment) {
        long minutes = 0;
        for (ScheduleResult res : assignment) {
            if (res.getSubject() != null && !res.isLunchBreak() && !res.isFreePeriod()) {
                minutes += Duration.between(res.getStartTime(), res.getEndTime()).toMinutes();
            }
        }
        return minutes;
    }

    private boolean isInstructorAssignedInCurrentAssignment(Long instructorId, LocalDate date, LocalTime start, LocalTime end) {
        for (ScheduleResult res : currentAssignment) {
            if (res.getInstructor() != null && res.getInstructor().getInstructorId().equals(instructorId) 
                    && res.getDate().equals(date) && timesOverlap(res.getStartTime(), res.getEndTime(), start, end)) {
                return true;
            }
        }
        return false;
    }

    private boolean isClassroomAssignedInCurrentAssignment(Long classroomId, LocalDate date, LocalTime start, LocalTime end) {
        for (ScheduleResult res : currentAssignment) {
            if (res.getClassroom() != null && res.getClassroom().getClassroomId().equals(classroomId) 
                    && res.getDate().equals(date) && timesOverlap(res.getStartTime(), res.getEndTime(), start, end)) {
                return true;
            }
        }
        return false;
    }

    private boolean timesOverlap(LocalTime start1, LocalTime end1, LocalTime start2, LocalTime end2) {
        return start1.isBefore(end2) && start2.isBefore(end1);
    }

    private static class SlotInstance {
        final LocalDate date;
        final TimeSlotTemplate template;

        SlotInstance(LocalDate date, TimeSlotTemplate template) {
            this.date = date;
            this.template = template;
        }
    }
}
