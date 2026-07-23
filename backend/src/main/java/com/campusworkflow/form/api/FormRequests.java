package com.campusworkflow.form.api;

import com.campusworkflow.form.schema.FormSchema;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Map;

public final class FormRequests {
    private FormRequests() {
    }

    public record CreateDefinition(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String code,
            @NotBlank @Size(max = 128) String name,
            @Size(max = 500) String description,
            @NotNull @Valid FormSchema schema
    ) {
    }

    public record UpdateDraft(
            @NotBlank @Size(max = 128) String name,
            @Size(max = 500) String description,
            @NotNull @Valid FormSchema schema
    ) {
    }

    public record Submission(
            @NotNull Map<String, JsonNode> data
    ) {
    }
}

