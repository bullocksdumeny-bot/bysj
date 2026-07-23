package com.campusworkflow.form.api;

import com.campusworkflow.form.schema.FormSchema;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class FormViews {
    private FormViews() {
    }

    public record VersionView(Long id, int versionNo, String status, FormSchema schema,
                              LocalDateTime createdAt, LocalDateTime publishedAt) {
    }

    public record DefinitionView(Long id, String code, String name, String description, String status,
                                 Long activeVersionId, List<VersionView> versions) {
    }

    public record PublishedFormView(Long id, String code, String name, String description,
                                    Long versionId, int versionNo, FormSchema schema) {
    }

    public record InstanceView(Long id, Long formDefinitionId, Long formVersionId, int versionNo,
                               Long applicantUserId, LocalDateTime submittedAt, FormSchema schema,
                               Map<String, JsonNode> data) {
    }
}

