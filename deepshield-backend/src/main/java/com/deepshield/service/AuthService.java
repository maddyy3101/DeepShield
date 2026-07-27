package com.deepshield.service;

import com.deepshield.dto.ApiDtos.*;
import com.deepshield.entity.*;
import com.deepshield.mapper.UserMapper;
import com.deepshield.repository.*;
import com.deepshield.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final RefreshTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final UserMapper userMapper;
    private final AuditService auditService;
    @Value("${app.jwt.refresh-expiration}")
    long refreshMillis;

    @Transactional
    public TokenResponse register(RegisterRequest r) {
        if (users.existsByEmailIgnoreCase(r.email()))
            throw new IllegalArgumentException("Email is already registered");
        var u = new User();
        u.setName(r.name());
        u.setEmail(r.email().toLowerCase());
        u.setPassword(encoder.encode(r.password()));
        u.setDesignation(r.designation());
        u.setOrganization(r.organization());
        Role.RoleName role = "ADMIN".equals(r.role()) ? Role.RoleName.ADMIN : Role.RoleName.INVESTIGATOR;
        u.setRole(roles.findByName(role).orElseThrow());
        users.save(u);
        return create(u);
    }

    public TokenResponse login(LoginRequest r, String ipAddress, String userAgent) {
        var u = users.findByEmailIgnoreCase(r.email())
                .orElseThrow(() -> new IllegalArgumentException("Invalid credentials"));
        if (!encoder.matches(r.password(), u.getPassword()) || u.getStatus() != User.Status.ACTIVE)
            throw new IllegalArgumentException("Invalid credentials");
        TokenResponse response = create(u);
        auditService.log(u, "LOGIN", ipAddress, userAgent);
        return response;
    }

    @Transactional
    public TokenResponse refresh(String raw) {
        var t = tokens.findByTokenAndRevokedFalse(raw).filter(x -> x.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new IllegalArgumentException("Invalid refresh token"));
        t.setRevoked(true);
        return create(t.getUser());
    }

    private TokenResponse create(User u) {
        String a = jwt.issue(u.getEmail(), u.getRole().getName().name()), r = UUID.randomUUID().toString();
        var t = new RefreshToken();
        t.setToken(r);
        t.setUser(u);
        t.setExpiresAt(Instant.now().plusMillis(refreshMillis));
        tokens.save(t);
        return new TokenResponse(a, r, "Bearer", jwt.expiry());
    }

    public UserResponse profile(User u) {
        return userMapper.toResponse(u);
    }
}
