package com.campusworkflow.workflowruntime.application;

import com.campusworkflow.workflowdesign.dsl.ConditionOperator;
import com.campusworkflow.workflowdesign.dsl.StructuredCondition;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class RuntimeConditionEvaluator {
    public ConditionEvaluation evaluate(StructuredCondition condition, Map<String, JsonNode> data) {
        JsonNode actual = data.get(condition.fieldKey());
        boolean result = actual != null && !actual.isNull()
                && compare(actual, condition.operator(), condition.value());
        return new ConditionEvaluation(condition.fieldKey(), actual, condition.operator().code(),
                condition.value(), result);
    }

    private boolean compare(JsonNode actual, ConditionOperator operator, JsonNode expected) {
        return switch (operator) {
            case EQ -> equal(actual, expected);
            case NEQ -> !equal(actual, expected);
            case GT -> numeric(actual, expected) > 0;
            case GTE -> numeric(actual, expected) >= 0;
            case LT -> numeric(actual, expected) < 0;
            case LTE -> numeric(actual, expected) <= 0;
            case CONTAINS -> contains(actual, expected);
            case NOT_CONTAINS -> !contains(actual, expected);
            case IN -> expected.isArray()
                    && java.util.stream.StreamSupport.stream(expected.spliterator(), false)
                    .anyMatch(item -> equal(actual, item));
        };
    }

    private boolean equal(JsonNode left, JsonNode right) {
        if (left.isNumber() && right.isNumber()) {
            return left.decimalValue().compareTo(right.decimalValue()) == 0;
        }
        return left.equals(right);
    }

    private int numeric(JsonNode left, JsonNode right) {
        BigDecimal leftValue = left.decimalValue();
        BigDecimal rightValue = right.decimalValue();
        return leftValue.compareTo(rightValue);
    }

    private boolean contains(JsonNode actual, JsonNode expected) {
        if (actual.isArray()) {
            return java.util.stream.StreamSupport.stream(actual.spliterator(), false)
                    .anyMatch(item -> equal(item, expected));
        }
        return actual.isTextual() && expected.isTextual()
                && actual.textValue().contains(expected.textValue());
    }
}
