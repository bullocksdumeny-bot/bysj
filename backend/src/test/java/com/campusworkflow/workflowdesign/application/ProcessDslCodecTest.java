package com.campusworkflow.workflowdesign.application;

import com.campusworkflow.identity.assignee.AssigneeRuleType;
import com.campusworkflow.workflowdesign.dsl.CanvasPosition;
import com.campusworkflow.workflowdesign.dsl.NodeDisplay;
import com.campusworkflow.workflowdesign.dsl.ProcessAssigneeRule;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.dsl.ProcessEdge;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProcessDslCodecTest {
    @Test
    void serializationRoundTripPreservesCanvasNodesEdgesAndRules() {
        ProcessDsl dsl = new ProcessDsl("1.0", "TEST_PROCESS", "Test", 9L, List.of(
                new ProcessNode("start", ProcessNodeType.START, "Start", new CanvasPosition(10, 20),
                        null, null, new NodeDisplay("entry", "#67C23A", "start")),
                new ProcessNode("approval", ProcessNodeType.APPROVAL, "Approve", new CanvasPosition(220, 20),
                        new ProcessAssigneeRule(AssigneeRuleType.SPECIFIED_ROLE, "COUNSELOR"),
                        60, new NodeDisplay("review", "#409EFF", "approval")),
                new ProcessNode("end", ProcessNodeType.END, "End", new CanvasPosition(440, 20),
                        null, null, new NodeDisplay(null, "#F56C6C", "end"))
        ), List.of(
                new ProcessEdge("e1", "start", "approval", null, null, false),
                new ProcessEdge("e2", "approval", "end", null, null, false)
        ));
        ProcessDslCodec codec = new ProcessDslCodec(JsonMapper.builder().findAndAddModules().build());

        ProcessDsl restored = codec.read(codec.write(dsl));

        assertThat(restored).isEqualTo(dsl);
        assertThat(restored.nodes().get(1).position()).isEqualTo(new CanvasPosition(220, 20));
    }
}
