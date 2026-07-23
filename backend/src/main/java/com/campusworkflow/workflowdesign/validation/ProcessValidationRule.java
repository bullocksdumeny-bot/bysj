package com.campusworkflow.workflowdesign.validation;

import java.util.List;

public interface ProcessValidationRule {
    List<ValidationIssue> validate(ProcessValidationContext context);
}
