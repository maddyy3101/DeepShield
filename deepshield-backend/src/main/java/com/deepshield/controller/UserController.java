package com.deepshield.controller;

import com.deepshield.dto.ApiDtos.UserResponse;
import com.deepshield.repository.UserRepository;
import lombok.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class UserController {
    private final UserRepository users;

    @GetMapping
    public List<UserResponse> list() {
        return users.findAll().stream()
                .map(u -> new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getDesignation(),
                        u.getOrganization(), u.getRole().getName().name(), u.getStatus().name(), u.getCreatedAt()))
                .toList();
    }
}
