package com.campusworkflow.workflowruntime.application;

import com.fasterxml.jackson.databind.JsonNode;

public record ConditionEvaluation(
        String fieldKey,
        JsonNode actualValue,
        String operator,
        JsonNode comparisonValue,
        boolean result
) {
}
