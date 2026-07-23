package com.campusworkflow.workflowruntime.api;

import com.campusworkflow.workflowruntime.domain.TaskAction;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;

public final class RuntimeRequests {
    private RuntimeRequests() {
    }

    public record Start(@NotNull Map<String, JsonNode> data) {
    }

    public record HandleTask(@NotNull TaskAction action, @Size(max = 500) String comment) {
    }

    public record Resubmit(@NotNull Map<String, JsonNode> data) {
    }
}
