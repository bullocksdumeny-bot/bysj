package com.campusworkflow.identity.application;

import com.campusworkflow.audit.application.AuditService;
import com.campusworkflow.audit.domain.AuditAction;
import com.campusworkflow.audit.domain.AuditResult;
import com.campusworkflow.common.api.ErrorCode;
import com.campusworkflow.common.exception.BusinessException;
import com.campusworkflow.identity.api.AuthResponse;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.identity.security.DatabaseUserDetailsService;
import com.campusworkflow.identity.security.JwtProperties;
import com.campusworkflow.identity.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final DatabaseUserDetailsService userDetailsService;
    private final JwtService jwtService;
    private final JwtProperties properties;
    private final RefreshTokenService refreshTokenService;
    private final AuditService auditService;

    public AuthService(AuthenticationManager authenticationManager,
                       DatabaseUserDetailsService userDetailsService,
                       JwtService jwtService,
                       JwtProperties properties,
                       RefreshTokenService refreshTokenService,
                       AuditService auditService) {
        this.authenticationManager = authenticationManager;
        this.userDetailsService = userDetailsService;
        this.jwtService = jwtService;
        this.properties = properties;
        this.refreshTokenService = refreshTokenService;
        this.auditService = auditService;
    }

    @Transactional
    public AuthResponse login(String username, String password, String ipAddress) {
        try {
            var authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password));
            AuthenticatedUser user = (AuthenticatedUser) authentication.getPrincipal();
            RefreshTokenService.IssuedRefreshToken refresh = refreshTokenService.issue(user.id(), ipAddress);
            auditService.record(user.id(), user.username(), AuditAction.LOGIN, "SESSION", null,
                    AuditResult.SUCCESS, "Login succeeded", ipAddress);
            return response(user, refresh.rawToken());
        } catch (AuthenticationException exception) {
            auditService.record(null, username, AuditAction.LOGIN, "SESSION", null,
                    AuditResult.FAILURE, "Invalid credentials", ipAddress);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, ErrorCode.INVALID_CREDENTIALS.message());
        }
    }

    @Transactional
    public AuthResponse refresh(String rawToken, String ipAddress) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(rawToken, ipAddress);
        AuthenticatedUser user = userDetailsService.loadById(rotation.userId());
        if (!user.isEnabled()) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN, ErrorCode.INVALID_TOKEN.message());
        }
        return response(user, rotation.token().rawToken());
    }

    @Transactional
    public void logout(String rawToken) {
        refreshTokenService.revoke(rawToken);
        auditService.recordCurrent(AuditAction.LOGOUT, "SESSION", null, AuditResult.SUCCESS, "Logout");
    }

    public AuthResponse current(AuthenticatedUser user) {
        return response(user, null);
    }

    private AuthResponse response(AuthenticatedUser user, String refreshToken) {
        return new AuthResponse(
                jwtService.createAccessToken(user),
                refreshToken,
                "Bearer",
                properties.accessTokenTtl().toSeconds(),
                new AuthResponse.CurrentUser(
                        user.id(), user.username(), user.displayName(), user.roles(), user.permissions())
        );
    }
}
