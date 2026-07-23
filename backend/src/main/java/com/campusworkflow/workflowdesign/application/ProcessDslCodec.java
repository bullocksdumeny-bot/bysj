package com.campusworkflow.workflowdesign.application;

import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class ProcessDslCodec {
    private final ObjectMapper objectMapper;

    public ProcessDslCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String write(ProcessDsl dsl) {
        try {
            return objectMapper.writeValueAsString(dsl);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize process DSL", exception);
        }
    }

    public ProcessDsl read(String json) {
        try {
            return objectMapper.readValue(json, ProcessDsl.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored process DSL is invalid", exception);
        }
    }
}

