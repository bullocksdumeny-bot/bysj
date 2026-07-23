package com.campusworkflow.workflowdesign.validation;

import com.campusworkflow.form.schema.FormFieldDefinition;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;

import java.util.Map;
import java.util.Set;

public record ProcessValidationContext(
        ProcessDsl dsl,
        Map<String, FormFieldDefinition> fields,
        Set<String> deprecatedFieldKeys
) {
}
