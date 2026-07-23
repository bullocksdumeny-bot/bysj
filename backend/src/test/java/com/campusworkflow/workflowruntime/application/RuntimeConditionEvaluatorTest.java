package com.campusworkflow.workflowruntime.application;

import com.campusworkflow.workflowdesign.dsl.ConditionOperator;
import com.campusworkflow.workflowdesign.dsl.StructuredCondition;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RuntimeConditionEvaluatorTest {
    private final JsonMapper json = JsonMapper.builder().build();
    private final RuntimeConditionEvaluator evaluator = new RuntimeConditionEvaluator();

    @Test
    void returnsTheSameFactsUsedToCalculateNumericRoute() {
        StructuredCondition condition = new StructuredCondition("days", ConditionOperator.LTE, json.valueToTree(3));
        ConditionEvaluation result = evaluator.evaluate(condition, Map.of("days", json.valueToTree(3)));

        assertThat(result.result()).isTrue();
        assertThat(result.fieldKey()).isEqualTo("days");
        assertThat(result.actualValue().intValue()).isEqualTo(3);
        assertThat(result.operator()).isEqualTo("lte");
        assertThat(result.comparisonValue().intValue()).isEqualTo(3);
    }

    @Test
    void supportsThreeRouteBoundaryDecisionsDeterministically() {
        var shortLeave = new StructuredCondition("days", ConditionOperator.LTE, json.valueToTree(3));
        var mediumLeave = new StructuredCondition("days", ConditionOperator.LTE, json.valueToTree(7));

        assertThat(evaluator.evaluate(shortLeave, Map.of("days", json.valueToTree(2))).result()).isTrue();
        assertThat(evaluator.evaluate(shortLeave, Map.of("days", json.valueToTree(5))).result()).isFalse();
        assertThat(evaluator.evaluate(mediumLeave, Map.of("days", json.valueToTree(5))).result()).isTrue();
        assertThat(evaluator.evaluate(mediumLeave, Map.of("days", json.valueToTree(8))).result()).isFalse();
    }
}
