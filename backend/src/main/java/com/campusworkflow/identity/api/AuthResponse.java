package com.campusworkflow.identity.api;

import java.util.List;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInSeconds,
        CurrentUser user
) {
    public record CurrentUser(
            Long id,
            String username,
            String displayName,
            List<String> roles,
            List<String> permissions
    ) {
    }
}

