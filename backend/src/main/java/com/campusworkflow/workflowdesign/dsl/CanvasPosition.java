package com.campusworkflow.workflowdesign.dsl;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record CanvasPosition(
        @Min(0) @Max(10000) int x,
        @Min(0) @Max(10000) int y
) {
}

