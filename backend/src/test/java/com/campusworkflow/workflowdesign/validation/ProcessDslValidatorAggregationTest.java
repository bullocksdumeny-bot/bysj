package com.campusworkflow.workflowdesign.validation;

import com.campusworkflow.form.application.FormSchemaCodec;
import com.campusworkflow.form.infrastructure.FormDefinitionMapper;
import com.campusworkflow.form.infrastructure.FormVersionMapper;
import com.campusworkflow.workflowdesign.dsl.CanvasPosition;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.dsl.ProcessEdge;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ProcessDslValidatorAggregationTest {
    @Test
    void returnsAllIssuesInsteadOfStoppingAtFirstFailure() {
        ProcessDslValidator validator = new ProcessDslValidator(mock(FormVersionMapper.class),
                mock(FormDefinitionMapper.class), mock(FormSchemaCodec.class),
                List.of(new GraphValidationRule(), new ConditionValidationRule()));
        ProcessDsl dsl = new ProcessDsl("1.0", "BROKEN_PROCESS", "Broken", 404L, List.of(
                new ProcessNode("start1", ProcessNodeType.START, "Start 1", new CanvasPosition(0, 0), null, null, null),
                new ProcessNode("start2", ProcessNodeType.START, "Start 2", new CanvasPosition(0, 0), null, null, null),
                new ProcessNode("orphan", ProcessNodeType.ACTION, "Orphan", new CanvasPosition(0, 0), null, null, null)
        ), List.of(new ProcessEdge("dangling", "start1", "missing", null, null, false)));

        ValidationReport report = validator.validate(dsl);

        assertThat(report.issues().stream().map(ValidationIssue::code)).contains(
                "FORM_VERSION_UNAVAILABLE", "GRAPH_INVALID_START_COUNT", "GRAPH_MISSING_END",
                "GRAPH_DANGLING_EDGE", "GRAPH_ISOLATED_NODE");
        assertThat(report.errorCount()).isGreaterThanOrEqualTo(5);
        assertThat(report.publishable()).isFalse();
    }
}
