package com.campusworkflow.form.schema;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record FormFieldDefinition(
        @NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") String stableKey,
        @NotBlank @Size(max = 128) String label,
        @NotNull FieldType type,
        boolean required,
        JsonNode defaultValue,
        @Size(max = 255) String placeholder,
        @Valid List<FieldOption> options,
        BigDecimal min,
        BigDecimal max,
        @Min(0) @Max(100000) Integer minLength,
        @Min(0) @Max(100000) Integer maxLength,
        @Size(max = 500) String regex,
        @Valid VisibleWhen visibleWhen,
        boolean sensitive,
        boolean masked,
        boolean exportable,
        List<@NotBlank @Size(max = 128) String> allowedFileTypes,
        @Min(1) @Max(52428800) Long maxFileSize
) {
    public List<FieldOption> safeOptions() {
        return options == null ? List.of() : options;
    }

    public List<String> safeAllowedFileTypes() {
        return allowedFileTypes == null ? List.of() : allowedFileTypes;
    }
}

