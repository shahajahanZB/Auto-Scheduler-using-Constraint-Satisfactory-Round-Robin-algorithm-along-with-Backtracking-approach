package shaz.scheduler.core.model;

import java.util.List;

public class SchedulingResponse {
    private final boolean success;
    private final String message;
    private final List<ScheduleResult> schedules;
    private final List<String> diagnosticErrors;

    public SchedulingResponse(boolean success, String message, List<ScheduleResult> schedules, List<String> diagnosticErrors) {
        this.success = success;
        this.message = message;
        this.schedules = schedules;
        this.diagnosticErrors = diagnosticErrors;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public List<ScheduleResult> getSchedules() {
        return schedules;
    }

    public List<String> getDiagnosticErrors() {
        return diagnosticErrors;
    }
}
