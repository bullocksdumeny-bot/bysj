package com.campusworkflow.workflowdesign;

import com.campusworkflow.form.reference.FieldReference;
import com.campusworkflow.form.reference.FormFieldReferenceQuery;
import org.springframework.stereotype.Component;
import com.campusworkflow.workflowdesign.application.ProcessDslCodec;
import com.campusworkflow.workflowdesign.infrastructure.WorkflowDefinitionMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads structured workflow conditions to protect stable form field keys from deletion or rename.
 */
@Component
public class FormFieldReferenceQueryAdapter implements FormFieldReferenceQuery {
    private final WorkflowDefinitionMapper mapper;
    private final ProcessDslCodec codec;

    public FormFieldReferenceQueryAdapter(WorkflowDefinitionMapper mapper, ProcessDslCodec codec) {
        this.mapper = mapper;
        this.codec = codec;
    }

    @Override
    public List<FieldReference> findReferences(Long formDefinitionId, String stableKey) {
        List<FieldReference> references = new ArrayList<>();
        mapper.findByFormDefinitionId(formDefinitionId).forEach(definition ->
                codec.read(definition.getDslJson()).safeEdges().stream()
                        .filter(edge -> edge.condition() != null
                                && stableKey.equals(edge.condition().fieldKey()))
                        .forEach(edge -> references.add(new FieldReference(
                                "WORKFLOW_EDGE", definition.getId() + ":" + edge.id(),
                                definition.getName() + " / " + (edge.label() == null ? edge.id() : edge.label())
                        )))
        );
        return List.copyOf(references);
    }
}
