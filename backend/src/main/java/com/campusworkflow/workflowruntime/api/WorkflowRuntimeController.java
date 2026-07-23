package com.campusworkflow.workflowruntime.api;

import com.campusworkflow.common.api.ApiResponse;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.workflowruntime.application.WorkflowRuntimeService;
import com.campusworkflow.workflowruntime.application.TaskCenterService;
import com.campusworkflow.workflowruntime.application.NotificationQueryService;
import com.campusworkflow.workflowruntime.application.SimulationService;
import com.campusworkflow.workflowruntime.application.SimulationCaseService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import com.fasterxml.jackson.databind.node.IntNode;

import java.util.List;

@RestController
@RequestMapping("/api/v1/runtime")
public class WorkflowRuntimeController {
    private final WorkflowRuntimeService service;
    private final TaskCenterService taskCenter;
    private final NotificationQueryService notificationQuery;
    private final SimulationService simulation;
    private final SimulationCaseService simulationCases;

    public WorkflowRuntimeController(WorkflowRuntimeService service, TaskCenterService taskCenter, NotificationQueryService notificationQuery, SimulationService simulation, SimulationCaseService simulationCases) {
        this.service = service; this.taskCenter = taskCenter; this.notificationQuery = notificationQuery; this.simulation = simulation; this.simulationCases = simulationCases;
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

    @PostMapping("/instances/{id}/retry-assignment")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public ApiResponse<RuntimeViews.Instance> retryAssignment(@PathVariable Long id,
                                                               @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.retryAssignment(id, actor));
    }

    @GetMapping("/tasks/mine")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public ApiResponse<List<RuntimeViews.Task>> tasks(@AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.myTasks(actor));
    }

    @GetMapping("/task-center")
    @PreAuthorize("hasAuthority('workflow:task:center')")
    public ApiResponse<com.baomidou.mybatisplus.extension.plugins.pagination.Page<RuntimeViews.Task>> taskCenter(
            @RequestParam(defaultValue="TODO") String box, @RequestParam(defaultValue="1") int page,
            @RequestParam(defaultValue="20") int size, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(taskCenter.page(box, page, size, actor));
    }

    @PostMapping("/tasks/{id}/transfer")
    @PreAuthorize("hasAuthority('workflow:task:transfer')")
    public ApiResponse<Void> transfer(@PathVariable Long id, @Valid @RequestBody TaskCenterRequests.Transfer request,
                                      @AuthenticationPrincipal AuthenticatedUser actor) { taskCenter.transfer(id, request, actor); return ApiResponse.success(null); }

    @PostMapping("/delegations")
    @PreAuthorize("hasAuthority('workflow:task:delegate')")
    public ApiResponse<Void> delegate(@Valid @RequestBody TaskCenterRequests.Delegation request,
                                      @AuthenticationPrincipal AuthenticatedUser actor) { taskCenter.delegate(request, actor); return ApiResponse.success(null); }

    @PostMapping("/tasks/{id}/nudge")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public ApiResponse<Void> nudge(@PathVariable Long id, @Valid @RequestBody TaskCenterRequests.Nudge request,
                                   @AuthenticationPrincipal AuthenticatedUser actor) { taskCenter.nudge(id, request, actor); return ApiResponse.success(null); }

    @GetMapping("/notifications/mine")
    @PreAuthorize("hasAuthority('workflow:task:center')")
    public ApiResponse<List<NotificationViews>> notifications(@AuthenticationPrincipal AuthenticatedUser actor) { return ApiResponse.success(notificationQuery.mine(actor)); }

    @PostMapping("/notifications/{id}/read")
    @PreAuthorize("hasAuthority('workflow:task:center')")
    public ApiResponse<Void> readNotification(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser actor) { notificationQuery.read(id, actor); return ApiResponse.success(null); }

    @PostMapping("/simulation/run")
    @PreAuthorize("hasAuthority('workflow:simulate')")
    public ApiResponse<SimulationViews.Run> simulate(@Valid @RequestBody SimulationRequests.Run request) { return ApiResponse.success(simulation.run(request)); }

    @PostMapping("/simulation/cases")
    @PreAuthorize("hasAuthority('workflow:simulate')")
    public ApiResponse<Long> saveSimulationCase(@Valid @RequestBody SimulationRequests.SaveCase request, @AuthenticationPrincipal AuthenticatedUser actor) { return ApiResponse.success(simulationCases.save(request, actor)); }

    @GetMapping("/simulation/cases/{versionId}")
    @PreAuthorize("hasAuthority('workflow:simulate')")
    public ApiResponse<List<com.campusworkflow.workflowruntime.domain.SimulationTestCase>> simulationCases(@PathVariable Long versionId) { return ApiResponse.success(simulationCases.list(versionId)); }

    @GetMapping("/simulation/boundaries")
    @PreAuthorize("hasAuthority('workflow:simulate')")
    public ApiResponse<List<SimulationViews.BoundaryCase>> boundaries(@RequestParam String fieldKey, @RequestParam int threshold) { return ApiResponse.success(simulation.boundaries(fieldKey, IntNode.valueOf(threshold))); }

    @PostMapping("/tasks/{id}/handle")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public ApiResponse<RuntimeViews.Instance> handle(
            @PathVariable Long id,
            @Valid @RequestBody RuntimeRequests.HandleTask request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.handleTask(id, request, actor));
    }
}
