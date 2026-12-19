package com.deepshield.controller;

import com.deepshield.dto.ApiDtos.*;
import com.deepshield.entity.User;
import com.deepshield.security.RateLimitFilter;
import com.deepshield.service.AuthService;
import jakarta.validation.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService service;
    private final RateLimitFilter rateLimit;

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody RegisterRequest r) {
        return service.register(r);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest r, HttpServletRequest request) {
        rateLimit.checkLogin(request.getRemoteAddr(), r.email());
        return service.login(r, request.getRemoteAddr(), request.getHeader("User-Agent"));
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest r) {
        return service.refresh(r.refreshToken());
    }

    @PostMapping("/logout")
    public void logout(@RequestBody(required = false) RefreshRequest r) {
        service.logout(r == null ? null : r.refreshToken());
    }

    @PostMapping("/forgot-password")
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest r) {
        service.forgotPassword(r.email());
    }

    @PostMapping("/reset-password")
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest r) {
        service.resetPassword(r.token(), r.newPassword());
    }

    @GetMapping("/profile")
    public UserResponse profile(@AuthenticationPrincipal User u) {
        return service.profile(u);
    }
}
