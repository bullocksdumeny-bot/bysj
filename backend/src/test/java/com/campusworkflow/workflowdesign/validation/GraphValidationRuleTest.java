package com.campusworkflow.workflowdesign.validation;

import com.campusworkflow.workflowdesign.dsl.CanvasPosition;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.dsl.ProcessEdge;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GraphValidationRuleTest {
    private final GraphValidationRule rule = new GraphValidationRule();

    @Test
    void acceptsWellFormedDag() {
        assertThat(validate(valid())).isEmpty();
    }

    @Test
    void reportsInvalidStartAndMissingEnd() {
        ProcessDsl dsl = dsl(List.of(node("a", ProcessNodeType.START), node("b", ProcessNodeType.START)),
                List.of(edge("e", "a", "b")));
        assertThat(codes(validate(dsl))).contains("GRAPH_INVALID_START_COUNT", "GRAPH_MISSING_END");
    }

    @Test
    void reportsIsolatedUnreachableAndCannotReachEndNodes() {
        ProcessDsl base = valid();
        ProcessDsl dsl = dsl(List.of(base.nodes().get(0), base.nodes().get(1), node("isolated", ProcessNodeType.ACTION),
                node("dead", ProcessNodeType.ACTION), base.nodes().get(2)),
                List.of(edge("e1", "start", "approval"), edge("e2", "approval", "end"),
                        edge("e3", "dead", "approval")));
        assertThat(codes(validate(dsl))).contains("GRAPH_ISOLATED_NODE", "GRAPH_UNREACHABLE_FROM_START",
                "GRAPH_CANNOT_REACH_END");
    }

    @Test
    void reportsDanglingAndDuplicateConnections() {
        ProcessDsl base = valid();
        ProcessDsl dsl = dsl(base.nodes(), List.of(edge("e1", "start", "approval"),
                edge("e2", "start", "approval"), edge("e3", "missing", "end"),
                edge("e4", "approval", "end")));
        assertThat(codes(validate(dsl))).contains("GRAPH_DUPLICATE_EDGE", "GRAPH_DANGLING_EDGE");
    }

    @Test
    void reportsDirectedCycleAndInvalidExit() {
        ProcessDsl base = valid();
        ProcessDsl dsl = dsl(base.nodes(), List.of(edge("e1", "start", "approval"),
                edge("e2", "approval", "end"), edge("e3", "end", "approval")));
        assertThat(codes(validate(dsl))).contains("GRAPH_DIRECTED_CYCLE", "GRAPH_INVALID_NODE_EXIT");
    }

    private List<ValidationIssue> validate(ProcessDsl dsl) {
        return rule.validate(new ProcessValidationContext(dsl, Map.of(), Set.of()));
    }

    private Set<String> codes(List<ValidationIssue> issues) {
        return issues.stream().map(ValidationIssue::code).collect(java.util.stream.Collectors.toSet());
    }

    private ProcessDsl valid() {
        return dsl(List.of(node("start", ProcessNodeType.START), node("approval", ProcessNodeType.APPROVAL),
                        node("end", ProcessNodeType.END)),
                List.of(edge("e1", "start", "approval"), edge("e2", "approval", "end")));
    }

    private ProcessDsl dsl(List<ProcessNode> nodes, List<ProcessEdge> edges) {
        return new ProcessDsl("1.0", "TEST_PROCESS", "Test", 1L, nodes, edges);
    }

    private ProcessNode node(String id, ProcessNodeType type) {
        return new ProcessNode(id, type, id, new CanvasPosition(0, 0), null, null, null);
    }

    private ProcessEdge edge(String id, String source, String target) {
        return new ProcessEdge(id, source, target, null, null, false);
    }
}
