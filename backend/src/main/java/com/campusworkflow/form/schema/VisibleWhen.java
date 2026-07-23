package com.campusworkflow.form.schema;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record VisibleWhen(
        @NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") String fieldKey,
        @NotNull VisibleOperator operator,
        JsonNode value
) {
}

