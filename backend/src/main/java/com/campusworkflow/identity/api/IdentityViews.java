package com.campusworkflow.identity.api;

import java.util.List;

public final class IdentityViews {
    private IdentityViews() {
    }

    public record UserView(Long id, String username, String displayName, String email, boolean enabled,
                           List<Long> roleIds, List<Long> departmentIds) {
    }

    public record RoleView(Long id, String code, String name, String description, boolean builtIn,
                           boolean enabled, List<Long> permissionIds) {
    }
}

