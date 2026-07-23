package com.campusworkflow.ai.application;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Duration;

public interface AiModelGateway {
    AiModelResult generate(String systemPrompt, String userRequirement, Duration timeout);
    record AiModelResult(JsonNode output, String model, String promptTemplateVersion, long latencyMs, Integer inputTokens, Integer outputTokens) {}
}
