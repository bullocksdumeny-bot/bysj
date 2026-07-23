package com.campusworkflow.workflowdesign.api;

import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.validation.ValidationReport;

import java.time.LocalDateTime;
import java.util.List;

public final class WorkflowViews {
    private WorkflowViews() {
    }

    public record Definition(
            Long id,
            String code,
            String name,
            String description,
            Long formVersionId,
            String status,
            String lifecycleStatus,
            Long activeVersionId,
            ProcessDsl dsl,
            LocalDateTime updatedAt,
            Integer version, Long testedBy, LocalDateTime testedAt, String testComment, String reviewComment
    ) {
    }

    public record Preview(
            ProcessDsl dsl,
            ValidationReport validation
    ) {
    }

    public record Diff(String fromVersion, String toVersion, List<DiffItem> items,
                       List<ImpactItem> impacts) { }
    public record DiffItem(String category, String objectId, String change,
                           String beforeValue, String afterValue, String severity) { }
    public record ImpactItem(String severity, String objectType, String objectId, String message) { }
}
