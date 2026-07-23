package com.campusworkflow.form.api;

import com.campusworkflow.common.api.ApiResponse;
import com.campusworkflow.form.application.FormDefinitionService;
import com.campusworkflow.form.reference.FieldReference;
import com.campusworkflow.identity.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class FormDefinitionController {
    private final FormDefinitionService service;

    public FormDefinitionController(FormDefinitionService service) {
        this.service = service;
    }

    @GetMapping("/admin/forms")
    @PreAuthorize("hasAuthority('form:definition:read')")
    public ApiResponse<List<FormViews.DefinitionView>> list() {
        return ApiResponse.success(service.list());
    }

    @GetMapping("/admin/forms/{id}")
    @PreAuthorize("hasAuthority('form:definition:read')")
    public ApiResponse<FormViews.DefinitionView> get(@PathVariable Long id) {
        return ApiResponse.success(service.get(id));
    }

    @PostMapping("/admin/forms")
    @PreAuthorize("hasAuthority('form:definition:write')")
    public ApiResponse<FormViews.DefinitionView> create(@Valid @RequestBody FormRequests.CreateDefinition request,
                                                        @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.create(request, user));
    }

    @PutMapping("/admin/forms/{id}/draft")
    @PreAuthorize("hasAuthority('form:definition:write')")
    public ApiResponse<FormViews.DefinitionView> updateDraft(
            @PathVariable Long id,
            @Valid @RequestBody FormRequests.UpdateDraft request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.updateDraft(id, request, user));
    }

    @PostMapping("/admin/forms/{id}/revisions")
    @PreAuthorize("hasAuthority('form:definition:write')")
    public ApiResponse<FormViews.DefinitionView> createRevision(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.createRevision(id, user));
    }

    @PostMapping("/admin/forms/{id}/publish")
    @PreAuthorize("hasAuthority('form:definition:publish')")
    public ApiResponse<FormViews.DefinitionView> publish(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.publish(id, user));
    }

    @PostMapping("/admin/forms/{id}/disable")
    @PreAuthorize("hasAuthority('form:definition:publish')")
    public ApiResponse<FormViews.DefinitionView> disable(@PathVariable Long id) {
        return ApiResponse.success(service.disable(id));
    }

    @GetMapping("/admin/forms/{id}/fields/{stableKey}/references")
    @PreAuthorize("hasAuthority('form:definition:read')")
    public ApiResponse<List<FieldReference>> references(@PathVariable Long id, @PathVariable String stableKey) {
        return ApiResponse.success(service.references(id, stableKey));
    }

    @GetMapping("/forms")
    @PreAuthorize("hasAuthority('form:submit')")
    public ApiResponse<List<FormViews.PublishedFormView>> publishedForms() {
        return ApiResponse.success(service.publishedForms());
    }

    @GetMapping("/forms/{id}")
    @PreAuthorize("hasAuthority('form:submit')")
    public ApiResponse<FormViews.PublishedFormView> publishedForm(@PathVariable Long id) {
        return ApiResponse.success(service.publishedForm(id));
    }
}

