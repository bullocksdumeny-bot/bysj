package com.campusworkflow.workflowdesign.dsl;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProcessEdge(
        @NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_-]{0,63}") String id,
        @NotBlank String sourceNodeId,
        @NotBlank String targetNodeId,
        @Size(max = 128) String label,
        @Valid StructuredCondition condition,
        boolean defaultBranch
) {
}
