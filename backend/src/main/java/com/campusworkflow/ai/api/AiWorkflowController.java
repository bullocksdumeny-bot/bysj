package com.campusworkflow.ai.api;

import com.campusworkflow.ai.application.AiWorkflowService;
import com.campusworkflow.common.api.ApiResponse;
import com.campusworkflow.identity.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ai/workflow")
public class AiWorkflowController {
    private final AiWorkflowService service;
    public AiWorkflowController(AiWorkflowService service){this.service=service;}
    @PostMapping("/sessions") @PreAuthorize("hasAuthority('workflow:design')") public ApiResponse<AiWorkflowViews.Session> create(@Valid @RequestBody AiWorkflowRequests.CreateSession request,@AuthenticationPrincipal AuthenticatedUser actor){return ApiResponse.success(service.create(request,actor));}
    @GetMapping("/sessions/{id}") @PreAuthorize("hasAnyAuthority('workflow:design','workflow:review')") public ApiResponse<AiWorkflowViews.Session> get(@PathVariable long id,@AuthenticationPrincipal AuthenticatedUser actor){return ApiResponse.success(service.get(id,actor));}
    @PostMapping("/sessions/{id}/generate") @PreAuthorize("hasAuthority('workflow:design')") public ApiResponse<AiWorkflowViews.Draft> generate(@PathVariable long id,@Valid @RequestBody AiWorkflowRequests.CreateSession request,@AuthenticationPrincipal AuthenticatedUser actor){return ApiResponse.success(service.generate(id,request.requirement(),actor));}
    @PostMapping("/sessions/{id}/clarify") @PreAuthorize("hasAuthority('workflow:design')") public ApiResponse<AiWorkflowViews.Session> clarify(@PathVariable long id,@Valid @RequestBody AiWorkflowRequests.Clarify request,@AuthenticationPrincipal AuthenticatedUser actor){return ApiResponse.success(service.clarify(id,request,actor));}
    @PostMapping("/sessions/{id}/accept") @PreAuthorize("hasAuthority('workflow:design')") public ApiResponse<Long> accept(@PathVariable long id,@Valid @RequestBody AiWorkflowRequests.Accept request,@AuthenticationPrincipal AuthenticatedUser actor){return ApiResponse.success(service.accept(id,request,actor));}
    @PostMapping("/sessions/{id}/validate") @PreAuthorize("hasAnyAuthority('workflow:design','workflow:review')") public ApiResponse<AiWorkflowViews.Validation> validate(@PathVariable long id,@Valid @RequestBody AiWorkflowRequests.Validate request,@AuthenticationPrincipal AuthenticatedUser actor){return ApiResponse.success(service.validate(id,request.processDraft(),actor));}
    @PostMapping("/simulate") @PreAuthorize("hasAnyAuthority('workflow:simulate','workflow:design','workflow:review')") public ApiResponse<com.campusworkflow.workflowruntime.api.SimulationViews.Run> simulate(@Valid @RequestBody AiWorkflowRequests.Simulate request){return ApiResponse.success(service.simulate(request.processDsl(),request.formData(),request.decisions()));}
    @PostMapping("/patch-preview") @PreAuthorize("hasAuthority('workflow:design')") public ApiResponse<AiWorkflowViews.PatchPreview> patch(@Valid @RequestBody AiWorkflowRequests.PatchPreview request){return ApiResponse.success(service.patch(request.processDsl(),request.patch()));}
    @PostMapping("/sessions/{id}/revisions/{revisionId}/patch") @PreAuthorize("hasAuthority('workflow:design')") public ApiResponse<AiWorkflowViews.Draft> applyPatch(@PathVariable long id,@PathVariable long revisionId,@Valid @RequestBody AiWorkflowRequests.PatchPreview request,@AuthenticationPrincipal AuthenticatedUser actor){return ApiResponse.success(service.applyPatch(id,revisionId,request.patch(),actor));}
}
