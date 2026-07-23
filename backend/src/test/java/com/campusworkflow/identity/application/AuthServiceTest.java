package com.campusworkflow.identity.application;

import com.campusworkflow.audit.application.AuditService;
import com.campusworkflow.audit.domain.AuditAction;
import com.campusworkflow.audit.domain.AuditResult;
import com.campusworkflow.common.exception.BusinessException;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.identity.security.DatabaseUserDetailsService;
import com.campusworkflow.identity.security.JwtProperties;
import com.campusworkflow.identity.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {
    private AuthenticationManager authenticationManager;
    private RefreshTokenService refreshTokenService;
    private AuditService auditService;
    private AuthService service;

    @BeforeEach
    void setUp() {
        authenticationManager = mock(AuthenticationManager.class);
        DatabaseUserDetailsService userDetailsService = mock(DatabaseUserDetailsService.class);
        JwtService jwtService = mock(JwtService.class);
        refreshTokenService = mock(RefreshTokenService.class);
        auditService = mock(AuditService.class);
        JwtProperties properties = new JwtProperties(
                "test", Duration.ofMinutes(15), Duration.ofDays(7), "unused");
        service = new AuthService(authenticationManager, userDetailsService, jwtService, properties,
                refreshTokenService, auditService);
        when(jwtService.createAccessToken(any())).thenReturn("access-token");
    }

    @Test
    void loginSuccessIssuesTokensAndAudit() {
        AuthenticatedUser user = new AuthenticatedUser(
                1L, "admin", "hash", "Admin", true,
                List.of("SYSTEM_ADMIN"), List.of("identity:user:read"));
        when(authenticationManager.authenticate(any())).thenReturn(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        when(refreshTokenService.issue(1L, "127.0.0.1")).thenReturn(
                new RefreshTokenService.IssuedRefreshToken("refresh-token", LocalDateTime.now().plusDays(7)));

        var response = service.login("admin", "password", "127.0.0.1");

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-token");
        verify(auditService).record(1L, "admin", AuditAction.LOGIN, "SESSION", null,
                AuditResult.SUCCESS, "Login succeeded", "127.0.0.1");
    }

    @Test
    void loginFailureIsAuditedWithoutLeakingPassword() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> service.login("unknown", "secret", "127.0.0.1"))
                .isInstanceOf(BusinessException.class);
        verify(auditService).record(null, "unknown", AuditAction.LOGIN, "SESSION", null,
                AuditResult.FAILURE, "Invalid credentials", "127.0.0.1");
    }
}

