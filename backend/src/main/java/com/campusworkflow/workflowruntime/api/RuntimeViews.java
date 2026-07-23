package com.campusworkflow.workflowruntime.api;

import com.campusworkflow.form.schema.FormSchema;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class RuntimeViews {
    private RuntimeViews() {
    }

    public record PublishedProcess(Long definitionId, Long processVersionId, Integer versionNo,
                                   String code, String name, String description,
                                   Long formVersionId, FormSchema formSchema) {
    }

    public record Task(Long id, Long processInstanceId, Integer roundNumber, String processName, String nodeId,
                       Long assigneeUserId,
                       String nodeName, String nodeType, String status, LocalDateTime createdAt) {
    }

    public record History(Long id, Integer roundNumber, Long taskInstanceId, String eventType, String fromNodeId,
                          String toNodeId, Long actorUserId, JsonNode detail,
                          LocalDateTime occurredAt) {
    }

    public record FormRevision(Long id, Integer revisionNumber, String submissionType,
                               Long sourceTaskId, Long formVersionId, Long createdBy,
                               LocalDateTime createdAt, String checksum, Map<String, JsonNode> data) {
    }

    public record Instance(Long id, Long processDefinitionId, Long processVersionId,
                           Integer processVersionNo, Long formVersionId, Long applicantUserId,
                           Integer currentRound, Long currentFormRevisionId,
                           String processName, String status, String currentNodeId,
                           String currentNodeName, Map<String, JsonNode> formData,
                           LocalDateTime startedAt, LocalDateTime completedAt,
                           List<FormRevision> formRevisions, List<History> history) {
    }
}
