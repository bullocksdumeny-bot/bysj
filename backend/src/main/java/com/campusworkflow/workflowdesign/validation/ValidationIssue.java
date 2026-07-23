package com.campusworkflow.workflowdesign.validation;

public record ValidationIssue(
        String code,
        ValidationSeverity severity,
        ValidationObjectType objectType,
        String objectId,
        String message,
        String suggestion
) {
}
