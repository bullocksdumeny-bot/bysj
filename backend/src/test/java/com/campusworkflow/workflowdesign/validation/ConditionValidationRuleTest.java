package com.campusworkflow.workflowdesign.validation;

import com.campusworkflow.form.schema.FieldType;
import com.campusworkflow.form.schema.FormFieldDefinition;
import com.campusworkflow.workflowdesign.dsl.CanvasPosition;
import com.campusworkflow.workflowdesign.dsl.ConditionOperator;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.dsl.ProcessEdge;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import com.campusworkflow.workflowdesign.dsl.StructuredCondition;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ConditionValidationRuleTest {
    private final ConditionValidationRule rule = new ConditionValidationRule();
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void acceptsCompatibleConditionsWithDefaultBranch() {
        assertThat(validate(List.of(condition("gt", ConditionOperator.GT, 3), defaultEdge()), Set.of())).isEmpty();
    }

    @Test
    void reportsMissingAndDeprecatedFieldsAndIncompatibleOperator() {
        ProcessEdge missing = new ProcessEdge("missing", "gateway", "a", null,
                new StructuredCondition("unknown", ConditionOperator.EQ, json.valueToTree("x")), false);
        ProcessEdge incompatible = new ProcessEdge("bad-op", "gateway", "b", null,
                new StructuredCondition("amount", ConditionOperator.CONTAINS, json.valueToTree("x")), false);
        assertThat(codes(validate(List.of(missing, incompatible, defaultEdge()), Set.of("amount"))))
                .contains("CONDITION_FIELD_NOT_FOUND", "CONDITION_OPERATOR_INCOMPATIBLE",
                        "CONDITION_FIELD_DEPRECATED");
    }

    @Test
    void reportsGapAtExactBoundaryForGreaterAndLessThanThree() {
        assertThat(codes(validate(List.of(condition("gt", ConditionOperator.GT, 3),
                condition("lt", ConditionOperator.LT, 3)), Set.of())))
                .contains("CONDITION_RANGE_GAP", "CONDITION_DEFAULT_BRANCH_MISSING");
    }

    @Test
    void reportsOverlapForGreaterThanAndGreaterThanOrEqualFiveThousand() {
        assertThat(codes(validate(List.of(condition("gt", ConditionOperator.GT, 5000),
                condition("gte", ConditionOperator.GTE, 5000), defaultEdge()), Set.of())))
                .contains("CONDITION_RANGE_OVERLAP");
    }

    @Test
    void reportsAlwaysTrueAndAlwaysFalseAgainstFieldBounds() {
        assertThat(codes(validate(List.of(condition("all", ConditionOperator.GTE, 0),
                condition("never", ConditionOperator.GT, 10000), defaultEdge()), Set.of())))
                .contains("CONDITION_ALWAYS_TRUE", "CONDITION_ALWAYS_FALSE");
    }

    @Test
    void reportsMissingOrMultipleDefaultBranches() {
        assertThat(codes(validate(List.of(condition("gt", ConditionOperator.GT, 3),
                condition("lte", ConditionOperator.LTE, 3)), Set.of())))
                .contains("CONDITION_DEFAULT_BRANCH_MISSING");
        assertThat(codes(validate(List.of(condition("gt", ConditionOperator.GT, 3),
                defaultEdge(), new ProcessEdge("default2", "gateway", "b", null, null, true)), Set.of())))
                .contains("CONDITION_MULTIPLE_DEFAULT_BRANCHES");
    }

    private List<ValidationIssue> validate(List<ProcessEdge> outgoing, Set<String> deprecated) {
        List<ProcessNode> nodes = List.of(node("gateway", ProcessNodeType.CONDITION),
                node("a", ProcessNodeType.END), node("b", ProcessNodeType.END));
        ProcessDsl dsl = new ProcessDsl("1.0", "TEST_PROCESS", "Test", 1L, nodes, outgoing);
        return rule.validate(new ProcessValidationContext(dsl, Map.of("amount", numberField()), deprecated));
    }

    private ProcessEdge condition(String id, ConditionOperator operator, int value) {
        return new ProcessEdge(id, "gateway", id.equals("gt") || id.equals("all") ? "a" : "b", null,
                new StructuredCondition("amount", operator, json.valueToTree(value)), false);
    }

    private ProcessEdge defaultEdge() {
        return new ProcessEdge("default", "gateway", "b", "其他", null, true);
    }

    private FormFieldDefinition numberField() {
        return new FormFieldDefinition("amount", "Amount", FieldType.NUMBER, true, null, null, List.of(),
                BigDecimal.ZERO, new BigDecimal("10000"), null, null, null, null,
                false, false, true, List.of(), null);
    }

    private ProcessNode node(String id, ProcessNodeType type) {
        return new ProcessNode(id, type, id, new CanvasPosition(0, 0), null, null, null);
    }

    private Set<String> codes(List<ValidationIssue> issues) {
        return issues.stream().map(ValidationIssue::code).collect(java.util.stream.Collectors.toSet());
    }
}
