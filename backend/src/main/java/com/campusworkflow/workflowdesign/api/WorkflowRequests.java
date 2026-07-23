package com.campusworkflow.workflowdesign.api;

import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class WorkflowRequests {
    private WorkflowRequests() {
    }

    public record Create(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String code,
            @NotBlank @Size(max = 128) String name,
            @Size(max = 500) String description,
            @NotNull @Valid ProcessDsl dsl
    ) {
    }

    public record Update(
            @NotBlank @Size(max = 128) String name,
            @Size(max = 500) String description,
            @NotNull @Valid ProcessDsl dsl
    ) {
    }

    public record Copy(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String code,
            @NotBlank @Size(max = 128) String name,
            @Size(max = 500) String description
    ) {
    }

    public record Publish(
            boolean confirmWarnings
    ) {
    }
}
