package com.campusworkflow.workflowdesign;

import com.campusworkflow.workflowdesign.application.ProcessDslCodec;
import com.campusworkflow.workflowdesign.domain.WorkflowDefinition;
import com.campusworkflow.workflowdesign.dsl.CanvasPosition;
import com.campusworkflow.workflowdesign.dsl.ConditionOperator;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.dsl.ProcessEdge;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import com.campusworkflow.workflowdesign.dsl.StructuredCondition;
import com.campusworkflow.workflowdesign.infrastructure.WorkflowDefinitionMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FormFieldReferenceQueryAdapterTest {
    @Test
    void findsStructuredConditionReferences() {
        ProcessDslCodec codec = new ProcessDslCodec(JsonMapper.builder().findAndAddModules().build());
        WorkflowDefinition definition = new WorkflowDefinition();
        definition.setId(7L);
        definition.setName("Test process");
        definition.setDslJson(codec.write(new ProcessDsl("1.0", "TEST", "Test", 3L, List.of(
                new ProcessNode("condition", ProcessNodeType.CONDITION, "Condition",
                        new CanvasPosition(0, 0), null, null, null)
        ), List.of(
                new ProcessEdge("edge1", "condition", "target", "High",
                        new StructuredCondition("amount", ConditionOperator.GT,
                                JsonMapper.builder().build().valueToTree(10)), false)
        ))));
        WorkflowDefinitionMapper mapper = mock(WorkflowDefinitionMapper.class);
        when(mapper.findByFormDefinitionId(2L)).thenReturn(List.of(definition));

        var references = new FormFieldReferenceQueryAdapter(mapper, codec)
                .findReferences(2L, "amount");

        assertThat(references).hasSize(1);
        assertThat(references.get(0).sourceId()).isEqualTo("7:edge1");
    }
}
