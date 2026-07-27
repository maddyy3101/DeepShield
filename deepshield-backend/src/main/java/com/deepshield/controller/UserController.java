package com.deepshield.controller;

import com.deepshield.dto.ApiDtos.*;
import com.deepshield.entity.User;
import com.deepshield.repository.UserRepository;
import com.deepshield.service.AuthService;
import jakarta.validation.Valid;
import lombok.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequiredArgsConstructor
public class UserController {
    private final UserRepository users;
    private final AuthService authService;

    @GetMapping("/api/users/me")
    public UserResponse me(@AuthenticationPrincipal User u) {
        return authService.profile(u);
    }

    @PutMapping("/api/users/me")
    public UserResponse updateMe(@AuthenticationPrincipal User u, @RequestBody UpdateProfileRequest r) {
        return authService.updateProfile(u, r);
    }

    @PutMapping("/api/users/change-password")
    public void changePassword(@AuthenticationPrincipal User u, @Valid @RequestBody ChangePasswordRequest r) {
        authService.changePassword(u, r);
    }

    @GetMapping("/api/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserResponse> list() {
        return users.findAll().stream()
                .map(u -> new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getDesignation(),
                        u.getOrganization(), u.getRole().getName().name(), u.getStatus().name(), u.getCreatedAt()))
                .toList();
    }
}
