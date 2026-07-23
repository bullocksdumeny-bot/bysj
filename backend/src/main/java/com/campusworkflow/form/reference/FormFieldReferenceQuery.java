package com.campusworkflow.form.reference;

import java.util.List;

public interface FormFieldReferenceQuery {
    List<FieldReference> findReferences(Long formDefinitionId, String stableKey);
}

