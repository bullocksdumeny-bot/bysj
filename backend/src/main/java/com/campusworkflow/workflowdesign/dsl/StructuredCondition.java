package com.campusworkflow.workflowdesign.dsl;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record StructuredCondition(
        @NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") String fieldKey,
        @NotNull ConditionOperator operator,
        @NotNull JsonNode value
) {
}

