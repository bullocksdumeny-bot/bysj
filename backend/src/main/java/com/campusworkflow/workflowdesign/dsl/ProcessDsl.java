package com.campusworkflow.workflowdesign.dsl;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ProcessDsl(
        @NotBlank @Pattern(regexp = "1\\.0") String dslVersion,
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String processKey,
        @NotBlank @Size(max = 128) String name,
        @NotNull Long formVersionId,
        @NotEmpty @Size(max = 200) List<@Valid ProcessNode> nodes,
        @Size(max = 500) List<@Valid ProcessEdge> edges
) {
    public List<ProcessEdge> safeEdges() {
        return edges == null ? List.of() : edges;
    }
}

