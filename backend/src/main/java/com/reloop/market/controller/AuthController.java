package com.reloop.market.controller;

import com.reloop.market.dto.auth.*;
import com.reloop.market.security.UserPrincipal;
import com.reloop.market.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication & Profile", description = "JWT registration, login, and authenticated user profile management")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register an Organization account (acts as both Supplier and Buyer) with BusinessProfile")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate credentials and issue JWT bearer token")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user and business profile")
    public ResponseEntity<CurrentUserResponse> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(authService.getCurrentUser(principal));
    }

    @PutMapping("/profile")
    @Operation(summary = "Update authenticated user name and writable business profile fields")
    public ResponseEntity<CurrentUserResponse> updateProfile(
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody UpdateProfileRequest request
    ) {
        return ResponseEntity.ok(authService.updateProfile(principal, request));
    }

    @PutMapping("/credentials")
    @Operation(summary = "Update authenticated user login email and/or password (returns fresh JWT)")
    public ResponseEntity<AuthResponse> updateCredentials(
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody UpdateCredentialsRequest request
    ) {
        return ResponseEntity.ok(authService.updateCredentials(principal, request));
    }
}
