package com.campusworkflow.form.validation;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

public record FormValidationResult(
        List<FieldValidationError> errors,
        Map<String, JsonNode> normalizedData
) {
    public boolean valid() {
        return errors.isEmpty();
    }
}

