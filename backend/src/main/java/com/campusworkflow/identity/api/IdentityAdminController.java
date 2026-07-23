package com.campusworkflow.identity.api;

import com.campusworkflow.common.api.ApiResponse;
import com.campusworkflow.identity.application.IdentityAdminService;
import com.campusworkflow.identity.domain.Department;
import com.campusworkflow.identity.domain.Permission;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
public class IdentityAdminController {
    private final IdentityAdminService service;

    public IdentityAdminController(IdentityAdminService service) {
        this.service = service;
    }

    @GetMapping("/users")
    @PreAuthorize("hasAuthority('identity:user:read')")
    public ApiResponse<List<IdentityViews.UserView>> users() {
        return ApiResponse.success(service.users());
    }

    @PostMapping("/users")
    @PreAuthorize("hasAuthority('identity:user:write')")
    public ApiResponse<IdentityViews.UserView> createUser(@Valid @RequestBody IdentityRequests.UserCreate request) {
        return ApiResponse.success(service.createUser(request));
    }

    @PutMapping("/users/{id}")
    @PreAuthorize("hasAuthority('identity:user:write')")
    public ApiResponse<IdentityViews.UserView> updateUser(@PathVariable Long id,
                                                          @Valid @RequestBody IdentityRequests.UserUpdate request) {
        return ApiResponse.success(service.updateUser(id, request));
    }

    @GetMapping("/departments")
    @PreAuthorize("hasAuthority('identity:department:read')")
    public ApiResponse<List<Department>> departments() {
        return ApiResponse.success(service.departments());
    }

    @PostMapping("/departments")
    @PreAuthorize("hasAuthority('identity:department:write')")
    public ApiResponse<Department> createDepartment(
            @Valid @RequestBody IdentityRequests.DepartmentUpsert request) {
        return ApiResponse.success(service.createDepartment(request));
    }

    @PutMapping("/departments/{id}")
    @PreAuthorize("hasAuthority('identity:department:write')")
    public ApiResponse<Department> updateDepartment(@PathVariable Long id,
                                                     @Valid @RequestBody IdentityRequests.DepartmentUpsert request) {
        return ApiResponse.success(service.updateDepartment(id, request));
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('identity:role:read')")
    public ApiResponse<List<IdentityViews.RoleView>> roles() {
        return ApiResponse.success(service.roles());
    }

    @PostMapping("/roles")
    @PreAuthorize("hasAuthority('identity:role:write')")
    public ApiResponse<IdentityViews.RoleView> createRole(@Valid @RequestBody IdentityRequests.RoleCreate request) {
        return ApiResponse.success(service.createRole(request));
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('identity:role:write')")
    public ApiResponse<IdentityViews.RoleView> updateRole(@PathVariable Long id,
                                                          @Valid @RequestBody IdentityRequests.RoleUpdate request) {
        return ApiResponse.success(service.updateRole(id, request));
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('identity:role:read')")
    public ApiResponse<List<Permission>> permissions() {
        return ApiResponse.success(service.permissions());
    }
}
