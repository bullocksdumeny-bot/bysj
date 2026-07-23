package com.campusworkflow.identity.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class IdentityRequests {
    private IdentityRequests() {
    }

    public record UserCreate(
            @NotBlank @Size(max = 64) String username,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotBlank @Size(max = 128) String displayName,
            @Email @Size(max = 255) String email,
            List<Long> roleIds,
            List<Long> departmentIds
    ) {
    }

    public record UserUpdate(
            @NotBlank @Size(max = 128) String displayName,
            @Email @Size(max = 255) String email,
            @NotNull Boolean enabled,
            @Size(min = 8, max = 72) String newPassword,
            List<Long> roleIds,
            List<Long> departmentIds
    ) {
    }

    public record DepartmentUpsert(
            Long parentId,
            @NotBlank @Size(max = 64) String code,
            @NotBlank @Size(max = 128) String name,
            Long leaderUserId,
            @NotNull Boolean enabled
    ) {
    }

    public record RoleCreate(
            @NotBlank @Size(max = 64) String code,
            @NotBlank @Size(max = 128) String name,
            @Size(max = 255) String description,
            List<Long> permissionIds
    ) {
    }

    public record RoleUpdate(
            @NotBlank @Size(max = 128) String name,
            @Size(max = 255) String description,
            @NotNull Boolean enabled,
            List<Long> permissionIds
    ) {
    }
}

