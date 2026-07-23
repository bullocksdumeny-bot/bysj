package com.campusworkflow.workflowruntime.api;

import com.campusworkflow.common.api.ApiResponse;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.workflowruntime.application.WorkflowRuntimeService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/runtime")
public class WorkflowRuntimeController {
    private final WorkflowRuntimeService service;

    public WorkflowRuntimeController(WorkflowRuntimeService service) {
        this.service = service;
    }

    @GetMapping("/processes")
    @PreAuthorize("hasAuthority('workflow:apply')")
    public ApiResponse<List<RuntimeViews.PublishedProcess>> published() {
        return ApiResponse.success(service.publishedProcesses());
    }

    @PostMapping("/processes/{definitionId}/instances")
    @PreAuthorize("hasAuthority('workflow:apply')")
    public ApiResponse<RuntimeViews.Instance> start(
            @PathVariable Long definitionId,
            @Valid @RequestBody RuntimeRequests.Start request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.start(definitionId, request, actor));
    }

    @GetMapping("/instances/mine")
    @PreAuthorize("hasAuthority('workflow:instance:read')")
    public ApiResponse<List<RuntimeViews.Instance>> mine(@AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.mine(actor));
    }

    @GetMapping("/instances/{id}")
    @PreAuthorize("hasAuthority('workflow:instance:read')")
    public ApiResponse<RuntimeViews.Instance> get(
            @PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.get(id, actor));
    }

    @PostMapping("/instances/{id}/resubmit")
    @PreAuthorize("hasAuthority('workflow:apply')")
    public ApiResponse<RuntimeViews.Instance> resubmit(
            @PathVariable Long id,
            @Valid @RequestBody RuntimeRequests.Resubmit request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.resubmit(id, request, actor));
    }

    @GetMapping("/tasks/mine")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public ApiResponse<List<RuntimeViews.Task>> tasks(@AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.myTasks(actor));
    }

    @PostMapping("/tasks/{id}/handle")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public ApiResponse<RuntimeViews.Instance> handle(
            @PathVariable Long id,
            @Valid @RequestBody RuntimeRequests.HandleTask request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.handleTask(id, request, actor));
    }
}
