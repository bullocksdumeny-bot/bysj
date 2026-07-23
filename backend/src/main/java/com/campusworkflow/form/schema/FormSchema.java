package com.campusworkflow.form.schema;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record FormSchema(
        @NotBlank @Size(max = 128) String title,
        @Size(max = 500) String description,
        @NotEmpty @Size(max = 200) List<@Valid FormFieldDefinition> fields
) {
}

