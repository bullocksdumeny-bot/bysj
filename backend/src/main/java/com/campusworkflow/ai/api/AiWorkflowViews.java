package com.campusworkflow.ai.api;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;

public final class AiWorkflowViews {
    private AiWorkflowViews() {}
    public record Session(Long id, String status, String requirement, List<String> clarificationQuestions,
                          List<String> assumptions, Long revisionId, int version) {}
    public record Draft(Long sessionId, Long revisionId, String status, String model,
                        JsonNode formDraft, JsonNode processDraft, List<String> validationErrors,
                        List<String> clarificationQuestions, long latencyMs, Integer inputTokens, Integer outputTokens) {}
    public record Validation(boolean valid, int errorCount, int warningCount, JsonNode report) {}
    public record PatchPreview(JsonNode before, JsonNode operations, JsonNode after,
                               boolean valid, List<String> errors, boolean requiresConfirmation) {}
}
