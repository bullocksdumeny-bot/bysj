package com.campusworkflow.workflowdesign.dsl;

import com.campusworkflow.identity.assignee.AssigneeRuleType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProcessAssigneeRule(
        @NotNull AssigneeRuleType type,
        @Size(max = 128) String value
) {
}

