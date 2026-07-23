package com.campusworkflow.ai.api;
import com.fasterxml.jackson.databind.JsonNode; import java.util.List;
public record AiDraftViews(String requirementSummary,JsonNode extractedFacts,List<String> assumptions,List<String> clarificationQuestions,List<String> unresolvedItems,JsonNode formDraft,JsonNode processDraft,String model,String promptTemplateVersion,long latencyMs,Integer inputTokens,Integer outputTokens,boolean valid,List<String> validationErrors) {}
