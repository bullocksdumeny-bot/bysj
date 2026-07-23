package com.campusworkflow.form.api;

import com.campusworkflow.common.api.ApiResponse;
import com.campusworkflow.form.application.FormInstanceService;
import com.campusworkflow.identity.security.AuthenticatedUser;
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
@RequestMapping("/api/v1")
public class FormInstanceController {
    private final FormInstanceService service;

    public FormInstanceController(FormInstanceService service) {
        this.service = service;
    }

    @PostMapping("/forms/{formDefinitionId}/instances")
    @PreAuthorize("hasAuthority('form:submit')")
    public ApiResponse<FormViews.InstanceView> submit(
            @PathVariable Long formDefinitionId,
            @Valid @RequestBody FormRequests.Submission request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.submit(formDefinitionId, request, user));
    }

    @GetMapping("/form-instances/mine")
    @PreAuthorize("hasAuthority('form:submit')")
    public ApiResponse<List<FormViews.InstanceView>> mine(
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.mine(user));
    }

    @GetMapping("/form-instances/{id}")
    public ApiResponse<FormViews.InstanceView> get(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.get(id, user));
    }
}
