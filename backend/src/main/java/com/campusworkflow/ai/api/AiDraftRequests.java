package com.campusworkflow.ai.api;
import jakarta.validation.constraints.NotBlank;
public record AiDraftRequests(@NotBlank String requirement) {}
