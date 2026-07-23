package com.campusworkflow.workflowdesign.validation;

import com.campusworkflow.form.schema.FieldType;
import com.campusworkflow.form.schema.FormFieldDefinition;
import com.campusworkflow.workflowdesign.dsl.ConditionOperator;
import com.campusworkflow.workflowdesign.dsl.ProcessEdge;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import com.campusworkflow.workflowdesign.dsl.StructuredCondition;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@Order(30)
public class ConditionValidationRule implements ProcessValidationRule {
    private static final Map<FieldType, Set<ConditionOperator>> ALLOWED = Map.ofEntries(
            Map.entry(FieldType.TEXT, Set.of(ConditionOperator.EQ, ConditionOperator.NEQ, ConditionOperator.CONTAINS)),
            Map.entry(FieldType.TEXTAREA, Set.of(ConditionOperator.EQ, ConditionOperator.NEQ, ConditionOperator.CONTAINS)),
            Map.entry(FieldType.NUMBER, Set.of(ConditionOperator.EQ, ConditionOperator.NEQ, ConditionOperator.GT,
                    ConditionOperator.GTE, ConditionOperator.LT, ConditionOperator.LTE)),
            Map.entry(FieldType.SELECT, Set.of(ConditionOperator.EQ, ConditionOperator.NEQ, ConditionOperator.IN)),
            Map.entry(FieldType.RADIO, Set.of(ConditionOperator.EQ, ConditionOperator.NEQ, ConditionOperator.IN)),
            Map.entry(FieldType.CHECKBOX, Set.of(ConditionOperator.CONTAINS, ConditionOperator.NOT_CONTAINS)),
            Map.entry(FieldType.DATE, Set.of(ConditionOperator.EQ, ConditionOperator.NEQ, ConditionOperator.GT,
                    ConditionOperator.GTE, ConditionOperator.LT, ConditionOperator.LTE)),
            Map.entry(FieldType.DATETIME, Set.of(ConditionOperator.EQ, ConditionOperator.NEQ, ConditionOperator.GT,
                    ConditionOperator.GTE, ConditionOperator.LT, ConditionOperator.LTE)),
            Map.entry(FieldType.FILE, Set.of(ConditionOperator.EQ, ConditionOperator.NEQ)),
            Map.entry(FieldType.USER_SELECTOR, Set.of(ConditionOperator.EQ, ConditionOperator.NEQ)),
            Map.entry(FieldType.DEPARTMENT_SELECTOR, Set.of(ConditionOperator.EQ, ConditionOperator.NEQ))
    );

    @Override
    public List<ValidationIssue> validate(ProcessValidationContext context) {
        List<ValidationIssue> issues = new ArrayList<>();
        Map<String, ProcessNode> nodes = new HashMap<>();
        context.dsl().nodes().forEach(node -> nodes.putIfAbsent(node.id(), node));
        Map<String, List<ProcessEdge>> conditionEdges = new HashMap<>();
        for (ProcessEdge edge : context.dsl().safeEdges()) {
            ProcessNode source = nodes.get(edge.sourceNodeId());
            if (source == null) continue;
            if (source.type() == ProcessNodeType.CONDITION) {
                conditionEdges.computeIfAbsent(source.id(), ignored -> new ArrayList<>()).add(edge);
                validateEdge(edge, context, issues);
            } else if (edge.condition() != null || edge.defaultBranch()) {
                issues.add(error("CONDITION_ON_NON_GATEWAY", ValidationObjectType.EDGE, edge.id(),
                        "只有条件网关的出口可以配置条件或默认分支。", "移除条件，或将起点改为 CONDITION。"));
            }
        }
        for (ProcessNode node : context.dsl().nodes()) {
            if (node.type() != ProcessNodeType.CONDITION) continue;
            List<ProcessEdge> outgoing = conditionEdges.getOrDefault(node.id(), List.of());
            long defaults = outgoing.stream().filter(ProcessEdge::defaultBranch).count();
            if (defaults == 0) {
                issues.add(error("CONDITION_DEFAULT_BRANCH_MISSING", ValidationObjectType.NODE, node.id(),
                        "条件网关缺少默认分支。", "指定一条无条件的默认分支处理未命中的值。"));
            } else if (defaults > 1) {
                issues.add(error("CONDITION_MULTIPLE_DEFAULT_BRANCHES", ValidationObjectType.NODE, node.id(),
                        "条件网关只能有一条默认分支。", "仅保留一个默认分支。"));
            }
            analyzeNumericRanges(node.id(), outgoing, context.fields(), defaults > 0, issues);
        }
        return issues;
    }

    private void validateEdge(ProcessEdge edge, ProcessValidationContext context, List<ValidationIssue> issues) {
        if (edge.defaultBranch()) {
            if (edge.condition() != null) {
                issues.add(error("CONDITION_DEFAULT_HAS_EXPRESSION", ValidationObjectType.EDGE, edge.id(),
                        "默认分支不能同时配置判断条件。", "清空条件，仅保留 defaultBranch=true。"));
            }
            return;
        }
        StructuredCondition condition = edge.condition();
        if (condition == null) {
            issues.add(error("CONDITION_EXPRESSION_MISSING", ValidationObjectType.EDGE, edge.id(),
                    "非默认分支缺少结构化条件。", "配置 fieldKey、operator 和 value。"));
            return;
        }
        FormFieldDefinition field = context.fields().get(condition.fieldKey());
        if (field == null) {
            issues.add(error("CONDITION_FIELD_NOT_FOUND", ValidationObjectType.EDGE, edge.id(),
                    "条件引用的字段不存在：" + condition.fieldKey(), "选择关联表单版本中的有效字段。"));
            return;
        }
        if (context.deprecatedFieldKeys().contains(condition.fieldKey())) {
            issues.add(error("CONDITION_FIELD_DEPRECATED", ValidationObjectType.FIELD, condition.fieldKey(),
                    "条件引用的字段已在当前活动表单版本中废弃。", "迁移到当前活动字段并重新确认条件语义。"));
        }
        if (!ALLOWED.getOrDefault(field.type(), Set.of()).contains(condition.operator())) {
            issues.add(error("CONDITION_OPERATOR_INCOMPATIBLE", ValidationObjectType.EDGE, edge.id(),
                    "运算符 " + condition.operator().code() + " 与字段类型 " + field.type() + " 不兼容。",
                    "使用该字段类型允许的运算符。"));
        }
    }

    private void analyzeNumericRanges(String nodeId, List<ProcessEdge> edges,
                                      Map<String, FormFieldDefinition> fields, boolean hasDefault,
                                      List<ValidationIssue> issues) {
        List<ProcessEdge> explicit = edges.stream()
                .filter(edge -> !edge.defaultBranch() && edge.condition() != null)
                .filter(edge -> {
                    FormFieldDefinition field = fields.get(edge.condition().fieldKey());
                    return field != null && field.type() == FieldType.NUMBER && edge.condition().value().isNumber();
                }).toList();
        if (explicit.isEmpty()) return;
        Set<String> fieldKeys = new HashSet<>();
        explicit.forEach(edge -> fieldKeys.add(edge.condition().fieldKey()));
        if (fieldKeys.size() != 1) {
            issues.add(warning("CONDITION_RANGE_ANALYSIS_SKIPPED", ValidationObjectType.NODE, nodeId,
                    "网关出口引用了不同字段，无法证明区间完整性。", "优先让同一网关围绕一个字段分支。"));
            return;
        }
        FormFieldDefinition field = fields.get(fieldKeys.iterator().next());
        Interval domain = new Interval(field.min(), true, field.max(), true);
        List<EdgeInterval> intervals = new ArrayList<>();
        for (ProcessEdge edge : explicit) {
            List<Interval> parts = intervals(edge.condition());
            boolean intersects = parts.stream().anyMatch(part -> intersect(part, domain) != null);
            if (!intersects) {
                issues.add(error("CONDITION_ALWAYS_FALSE", ValidationObjectType.EDGE, edge.id(),
                        "条件在字段允许范围内永远为假。", "调整比较值或字段边界。"));
            }
            if (covers(parts, domain)) {
                issues.add(warning("CONDITION_ALWAYS_TRUE", ValidationObjectType.EDGE, edge.id(),
                        "条件覆盖字段全部允许值，将遮蔽其他分支。", "缩小范围或改用默认分支。"));
            }
            parts.stream().map(part -> intersect(part, domain)).filter(java.util.Objects::nonNull)
                    .forEach(part -> intervals.add(new EdgeInterval(edge.id(), part)));
        }
        for (int i = 0; i < intervals.size(); i++) {
            for (int j = i + 1; j < intervals.size(); j++) {
                EdgeInterval left = intervals.get(i);
                EdgeInterval right = intervals.get(j);
                if (!left.edgeId.equals(right.edgeId) && intersect(left.interval, right.interval) != null) {
                    issues.add(error("CONDITION_RANGE_OVERLAP", ValidationObjectType.EDGE, right.edgeId,
                            "条件区间与连线 " + left.edgeId + " 重叠。", "调整边界的 >、>=、<、<= 或比较值。"));
                }
            }
        }
        if (!hasDefault && !covers(intervals.stream().map(EdgeInterval::interval).toList(), domain)) {
            issues.add(error("CONDITION_RANGE_GAP", ValidationObjectType.NODE, nodeId,
                    "条件区间存在未覆盖值。", "例如 >3 与 <3 会遗漏 ==3；补齐边界或增加默认分支。"));
        }
    }

    private List<Interval> intervals(StructuredCondition condition) {
        BigDecimal value = condition.value().decimalValue();
        return switch (condition.operator()) {
            case GT -> List.of(new Interval(value, false, null, false));
            case GTE -> List.of(new Interval(value, true, null, false));
            case LT -> List.of(new Interval(null, false, value, false));
            case LTE -> List.of(new Interval(null, false, value, true));
            case EQ -> List.of(new Interval(value, true, value, true));
            case NEQ -> List.of(new Interval(null, false, value, false), new Interval(value, false, null, false));
            default -> List.of();
        };
    }

    private boolean covers(List<Interval> parts, Interval domain) {
        List<Interval> clipped = parts.stream().map(part -> intersect(part, domain))
                .filter(java.util.Objects::nonNull)
                .sorted(Comparator.comparing(Interval::low, Comparator.nullsFirst(Comparator.naturalOrder())))
                .toList();
        if (clipped.isEmpty()) return false;
        Interval merged = clipped.get(0);
        if (!sameLowerCoverage(merged, domain)) return false;
        for (int index = 1; index < clipped.size(); index++) {
            Interval next = clipped.get(index);
            if (hasGap(merged, next)) return false;
            merged = merge(merged, next);
        }
        return sameUpperCoverage(merged, domain);
    }

    private boolean sameLowerCoverage(Interval value, Interval domain) {
        if (domain.low == null) return value.low == null;
        return value.low != null && value.low.compareTo(domain.low) == 0 && (value.lowClosed || !domain.lowClosed);
    }

    private boolean sameUpperCoverage(Interval value, Interval domain) {
        if (domain.high == null) return value.high == null;
        return value.high != null && value.high.compareTo(domain.high) == 0 && (value.highClosed || !domain.highClosed);
    }

    private boolean hasGap(Interval left, Interval right) {
        if (left.high == null || right.low == null) return false;
        int compare = left.high.compareTo(right.low);
        return compare < 0 || (compare == 0 && !left.highClosed && !right.lowClosed);
    }

    private Interval merge(Interval left, Interval right) {
        if (left.high == null) return left;
        if (right.high == null) return new Interval(left.low, left.lowClosed, null, false);
        int compare = left.high.compareTo(right.high);
        if (compare > 0) return left;
        if (compare < 0) return new Interval(left.low, left.lowClosed, right.high, right.highClosed);
        return new Interval(left.low, left.lowClosed, left.high, left.highClosed || right.highClosed);
    }

    private Interval intersect(Interval first, Interval second) {
        BigDecimal low;
        boolean lowClosed;
        if (first.low == null) { low = second.low; lowClosed = second.lowClosed; }
        else if (second.low == null) { low = first.low; lowClosed = first.lowClosed; }
        else {
            int compare = first.low.compareTo(second.low);
            low = compare >= 0 ? first.low : second.low;
            lowClosed = compare > 0 ? first.lowClosed : compare < 0 ? second.lowClosed
                    : first.lowClosed && second.lowClosed;
        }
        BigDecimal high;
        boolean highClosed;
        if (first.high == null) { high = second.high; highClosed = second.highClosed; }
        else if (second.high == null) { high = first.high; highClosed = first.highClosed; }
        else {
            int compare = first.high.compareTo(second.high);
            high = compare <= 0 ? first.high : second.high;
            highClosed = compare < 0 ? first.highClosed : compare > 0 ? second.highClosed
                    : first.highClosed && second.highClosed;
        }
        if (low != null && high != null) {
            int compare = low.compareTo(high);
            if (compare > 0 || (compare == 0 && (!lowClosed || !highClosed))) return null;
        }
        return new Interval(low, lowClosed, high, highClosed);
    }

    private ValidationIssue error(String code, ValidationObjectType type, String id,
                                  String message, String suggestion) {
        return new ValidationIssue(code, ValidationSeverity.ERROR, type, id, message, suggestion);
    }

    private ValidationIssue warning(String code, ValidationObjectType type, String id,
                                    String message, String suggestion) {
        return new ValidationIssue(code, ValidationSeverity.WARNING, type, id, message, suggestion);
    }

    private record Interval(BigDecimal low, boolean lowClosed, BigDecimal high, boolean highClosed) {
    }

    private record EdgeInterval(String edgeId, Interval interval) {
    }
}
