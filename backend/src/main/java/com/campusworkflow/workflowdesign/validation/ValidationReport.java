package com.campusworkflow.workflowdesign.validation;

import java.time.OffsetDateTime;
import java.util.List;

public record ValidationReport(
        String processKey,
        OffsetDateTime validatedAt,
        List<ValidationIssue> issues,
        long errorCount,
        long warningCount,
        boolean publishable
) {
    public static ValidationReport of(String processKey, List<ValidationIssue> issues) {
        List<ValidationIssue> immutable = List.copyOf(issues);
        long errors = immutable.stream().filter(issue -> issue.severity() == ValidationSeverity.ERROR).count();
        long warnings = immutable.stream().filter(issue -> issue.severity() == ValidationSeverity.WARNING).count();
        return new ValidationReport(processKey, OffsetDateTime.now(), immutable, errors, warnings, errors == 0);
    }
}
