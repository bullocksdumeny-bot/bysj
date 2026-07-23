package com.campusworkflow.workflowruntime.domain;

public enum ProcessInstanceStatus {
    RUNNING,
    WAITING_RESUBMISSION,
    REJECTED,
    COMPLETED
}
