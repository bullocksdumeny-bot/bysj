package com.campusworkflow.ai.api;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

public final class AiWorkflowRequests {
    private AiWorkflowRequests() {}
    public record CreateSession(@NotBlank String requirement) {}
    public record Clarify(@NotNull Map<String,String> answers) {}
    public record Validate(@NotNull JsonNode processDraft) {}
    public record Simulate(@NotNull JsonNode processDsl, @NotNull Map<String,JsonNode> formData,
                           @NotNull Map<String,String> decisions) {}
    public record PatchPreview(@NotNull JsonNode processDsl, @NotNull JsonNode patch) {}
    public record TestCase(String caseKey, String name, JsonNode inputData, JsonNode expectedPath, String expectedTerminal, JsonNode expectedConditions, JsonNode workflowActions, String source, boolean enabled, boolean required) {}
    public record Accept(long revisionId, int expectedSessionVersion) {}
}
