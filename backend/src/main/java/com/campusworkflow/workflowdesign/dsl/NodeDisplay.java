package com.campusworkflow.workflowdesign.dsl;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record NodeDisplay(
        @Size(max = 500) String description,
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String color,
        @Size(max = 64) String icon
) {
}

