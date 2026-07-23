package com.campusworkflow.workflowdesign.api;

import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.validation.ValidationReport;

import java.time.LocalDateTime;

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
            Long activeVersionId,
            ProcessDsl dsl,
            LocalDateTime updatedAt,
            Integer version
    ) {
    }

    public record Preview(
            ProcessDsl dsl,
            ValidationReport validation
    ) {
    }
}
