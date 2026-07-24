package com.campusworkflow.ai.api;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public final class AiTestRequests {
    private AiTestRequests() {}
    public record Generate(long revisionId) {}
    public record Run(long suiteId) {}
    public record TestCase(String caseKey, String name, JsonNode inputData, JsonNode expectedPath, String expectedTerminal,
                           JsonNode expectedConditions, JsonNode workflowActions, String source, boolean enabled, boolean required) {}
}
