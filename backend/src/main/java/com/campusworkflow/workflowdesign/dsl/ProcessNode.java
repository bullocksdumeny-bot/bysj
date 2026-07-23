package com.campusworkflow.workflowdesign.dsl;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProcessNode(
        @NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_-]{0,63}") String id,
        @NotNull ProcessNodeType type,
        @NotBlank @Size(max = 128) String name,
        @NotNull @Valid CanvasPosition position,
        @Valid ProcessAssigneeRule assigneeRule,
        @Min(1) @Max(525600) Integer timeLimitMinutes,
        @Valid NodeDisplay display
) {
}

