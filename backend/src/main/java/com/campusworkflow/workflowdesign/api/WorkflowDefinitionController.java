package com.campusworkflow.workflowdesign.api;

import com.campusworkflow.common.api.ApiResponse;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.workflowdesign.application.WorkflowDefinitionService;
import com.campusworkflow.workflowdesign.application.WorkflowDiffService;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import com.campusworkflow.workflowdesign.validation.ValidationReport;

@RestController
@RequestMapping("/api/v1/admin/processes")
public class WorkflowDefinitionController {
    private final WorkflowDefinitionService service;
    private final WorkflowDiffService diffService;

    public WorkflowDefinitionController(WorkflowDefinitionService service, WorkflowDiffService diffService) {
        this.service = service; this.diffService = diffService;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('workflow:design', 'workflow:review')")
    public ApiResponse<List<WorkflowViews.Definition>> list() {
        return ApiResponse.success(service.list());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('workflow:design', 'workflow:review')")
    public ApiResponse<WorkflowViews.Definition> get(@PathVariable Long id) {
        return ApiResponse.success(service.get(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('workflow:design')")
    public ApiResponse<WorkflowViews.Definition> create(
            @Valid @RequestBody WorkflowRequests.Create request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.create(request, user, "Created process draft"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('workflow:design')")
    public ApiResponse<WorkflowViews.Definition> update(
            @PathVariable Long id,
            @Valid @RequestBody WorkflowRequests.Update request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.update(id, request, user));
    }

    @PostMapping("/{id}/copy")
    @PreAuthorize("hasAuthority('workflow:design')")
    public ApiResponse<WorkflowViews.Definition> copy(
            @PathVariable Long id,
            @Valid @RequestBody WorkflowRequests.Copy request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.copy(id, request, user));
    }

    @PostMapping("/preview")
    @PreAuthorize("hasAnyAuthority('workflow:design', 'workflow:review')")
    public ApiResponse<WorkflowViews.Preview> preview(@Valid @RequestBody ProcessDsl dsl) {
        return ApiResponse.success(service.preview(dsl));
    }

    @GetMapping("/{id}/validation")
    @PreAuthorize("hasAnyAuthority('workflow:design', 'workflow:review')")
    public ApiResponse<ValidationReport> validate(@PathVariable Long id) {
        return ApiResponse.success(service.validate(id));
    }

    @GetMapping("/{id}/validation/export")
    @PreAuthorize("hasAnyAuthority('workflow:design', 'workflow:review')")
    public ResponseEntity<ValidationReport> exportValidation(@PathVariable Long id) {
        ValidationReport report = service.validate(id);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("process-" + id + "-validation.json", StandardCharsets.UTF_8).build();
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_JSON).body(report);
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAuthority('workflow:review')")
    public ApiResponse<WorkflowViews.Definition> publish(
            @PathVariable Long id,
            @RequestBody WorkflowRequests.Publish request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.publish(id, request, user));
    }

    @PostMapping("/{id}/ready-for-test")
    @PreAuthorize("hasAuthority('workflow:design')")
    public ApiResponse<WorkflowViews.Definition> readyForTest(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) { return ApiResponse.success(service.readyForTest(id, user)); }

    @PostMapping("/{id}/test-passed")
    @PreAuthorize("hasAnyAuthority('workflow:test','workflow:design')")
    public ApiResponse<WorkflowViews.Definition> testPassed(@PathVariable Long id, @RequestBody WorkflowRequests.TestResult request, @AuthenticationPrincipal AuthenticatedUser user) { return ApiResponse.success(service.testPassed(id, request, user)); }

    @PostMapping("/{id}/submit-review")
    @PreAuthorize("hasAuthority('workflow:design')")
    public ApiResponse<WorkflowViews.Definition> submitReview(@PathVariable Long id, @RequestBody WorkflowRequests.Review request, @AuthenticationPrincipal AuthenticatedUser user) { return ApiResponse.success(service.submitReview(id, request, user)); }

    @PostMapping("/{id}/disable")
    @PreAuthorize("hasAuthority('workflow:review')")
    public ApiResponse<WorkflowViews.Definition> disable(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) { return ApiResponse.success(service.disable(id, user)); }

    @PostMapping("/{id}/revision")
    @PreAuthorize("hasAuthority('workflow:design')")
    public ApiResponse<WorkflowViews.Definition> createRevision(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.createRevision(id, user));
    }

    @PostMapping("/import")
    @PreAuthorize("hasAuthority('workflow:design')")
    public ApiResponse<WorkflowViews.Definition> importDsl(
            @Valid @RequestBody WorkflowRequests.Create request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.importDsl(request, user));
    }

    @GetMapping("/{id}/export")
    @PreAuthorize("hasAnyAuthority('workflow:design', 'workflow:review')")
    public ResponseEntity<ProcessDsl> exportDsl(@PathVariable Long id) {
        ProcessDsl dsl = service.exportDsl(id);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(dsl.processKey() + ".json", StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(dsl);
    }

    @GetMapping("/versions/{fromVersionId}/diff/{toVersionId}")
    @PreAuthorize("hasAuthority('workflow:version:diff')")
    public ApiResponse<WorkflowViews.Diff> diff(@PathVariable Long fromVersionId, @PathVariable Long toVersionId) {
        return ApiResponse.success(diffService.diff(fromVersionId, toVersionId));
    }
}
