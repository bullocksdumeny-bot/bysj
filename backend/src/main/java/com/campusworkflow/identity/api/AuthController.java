package com.campusworkflow.identity.api;

import com.campusworkflow.common.api.ApiResponse;
import com.campusworkflow.identity.application.AuthService;
import com.campusworkflow.identity.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody AuthRequests.LoginRequest request,
                                           HttpServletRequest servletRequest) {
        return ApiResponse.success(authService.login(
                request.username(), request.password(), clientIp(servletRequest)));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(@Valid @RequestBody AuthRequests.RefreshRequest request,
                                             HttpServletRequest servletRequest) {
        return ApiResponse.success(authService.refresh(request.refreshToken(), clientIp(servletRequest)));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@Valid @RequestBody AuthRequests.LogoutRequest request) {
        authService.logout(request.refreshToken());
        return ApiResponse.success(null);
    }

    @GetMapping("/me")
    public ApiResponse<AuthResponse.CurrentUser> me(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(authService.current(user).user());
    }

    private String clientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}
