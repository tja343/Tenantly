package com.tenantly.crm.web.controller;

import com.tenantly.crm.security.TenantlyPrincipal;
import com.tenantly.crm.service.AuthService;
import com.tenantly.crm.service.UserService;
import com.tenantly.crm.web.dto.AuthResponse;
import com.tenantly.crm.web.dto.LoginRequest;
import com.tenantly.crm.web.dto.LogoutRequest;
import com.tenantly.crm.web.dto.RefreshRequest;
import com.tenantly.crm.web.dto.RegisterTenantRequest;
import com.tenantly.crm.web.dto.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Tenant onboarding, JWT login, token refresh, and logout")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    @PostMapping("/register-tenant")
    @Operation(summary = "Register a new tenant organization and initial TENANT_ADMIN user")
    public ResponseEntity<AuthResponse> registerTenant(@Valid @RequestBody RegisterTenantRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerTenant(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate with tenant slug, email, and password")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate refresh token and obtain a new JWT access token")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke an active refresh token")
    public ResponseEntity<Void> logout(@Valid @RequestBody LogoutRequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Operation(summary = "Get the currently authenticated user profile")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal TenantlyPrincipal principal) {
        return ResponseEntity.ok(userService.getCurrentUser(principal.userId()));
    }
}
