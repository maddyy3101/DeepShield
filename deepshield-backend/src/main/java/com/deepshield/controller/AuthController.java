package com.deepshield.controller;

import com.deepshield.dto.ApiDtos.*;
import com.deepshield.entity.User;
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

    @PostMapping("/register")
    public TokenResponse register(@Valid @RequestBody RegisterRequest r) {
        return service.register(r);
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest r, HttpServletRequest request) {
        return service.login(r, request.getRemoteAddr(), request.getHeader("User-Agent"));
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest r) {
        return service.refresh(r.refreshToken());
    }

    @GetMapping("/profile")
    public UserResponse profile(@AuthenticationPrincipal User u) {
        return service.profile(u);
    }
}
