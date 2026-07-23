package com.campusworkflow.form.application;

import com.campusworkflow.form.schema.FormSchema;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class FormSchemaCodec {
    private final ObjectMapper objectMapper;

    public FormSchemaCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String write(FormSchema schema) {
        try {
            return objectMapper.writeValueAsString(schema);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize form schema", exception);
        }
    }

    public FormSchema read(String json) {
        try {
            return objectMapper.readValue(json, FormSchema.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored form schema is invalid", exception);
        }
    }
}

