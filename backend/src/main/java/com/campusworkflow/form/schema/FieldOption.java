package com.campusworkflow.form.schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FieldOption(
        @NotBlank @Size(max = 128) String value,
        @NotBlank @Size(max = 128) String label
) {
}

