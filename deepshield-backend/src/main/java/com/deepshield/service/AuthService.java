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
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final UserMapper userMapper;
    private final AuditService auditService;
    @Value("${app.jwt.refresh-expiration}")
    long refreshMillis;

    @Transactional
    public AuthResponse register(RegisterRequest r) {
        Role.RoleName roleName = resolveRole(r.role());
        if (users.existsByEmailIgnoreCase(r.email()))
            throw new IllegalArgumentException("Email is already registered");
        var u = new User();
        u.setName(r.name());
        u.setEmail(r.email().toLowerCase());
        u.setPassword(encoder.encode(r.password()));
        u.setDesignation(r.designation());
        u.setOrganization(r.organization());
        Role assignedRole = roles.findByName(roleName)
                .orElseGet(() -> roles.save(new Role(roleName)));
        u.setRole(assignedRole);
        users.save(u);
        return authResponse(u);
    }

    public AuthResponse login(LoginRequest r, String ipAddress, String userAgent) {
        var u = users.findByEmailIgnoreCase(r.email())
                .orElseThrow(() -> new IllegalArgumentException("Invalid credentials"));
        if (!encoder.matches(r.password(), u.getPassword()) || u.getStatus() != User.Status.ACTIVE)
            throw new IllegalArgumentException("Invalid credentials");
        auditService.log(u, "LOGIN", ipAddress, userAgent);
        return authResponse(u);
    }

    @Transactional
    public TokenResponse refresh(String raw) {
        var t = tokens.findByTokenAndRevokedFalse(raw).filter(x -> x.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new IllegalArgumentException("Invalid refresh token"));
        t.setRevoked(true);
        return createToken(t.getUser());
    }

    /** Issues a password-reset token (stored in DB; in production this would be emailed). */
    @Transactional
    public String forgotPassword(String email) {
        // Always return success to avoid user enumeration
        users.findByEmailIgnoreCase(email).ifPresent(u -> {
            var prt = new PasswordResetToken();
            prt.setToken(UUID.randomUUID().toString());
            prt.setUser(u);
            prt.setExpiresAt(Instant.now().plusSeconds(3600));
            resetTokens.save(prt);
        });
        return "If that email is registered, a reset link has been sent.";
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        var prt = resetTokens.findByTokenAndUsedFalse(token)
                .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired reset token"));
        prt.setUsed(true);
        var u = prt.getUser();
        u.setPassword(encoder.encode(newPassword));
        users.save(u);
    }

    @Transactional
    public UserResponse updateProfile(User u, UpdateProfileRequest r) {
        if (r.name() != null && !r.name().isBlank()) u.setName(r.name());
        if (r.designation() != null) u.setDesignation(r.designation());
        if (r.organization() != null) u.setOrganization(r.organization());
        return userMapper.toResponse(users.save(u));
    }

    @Transactional
    public void changePassword(User u, ChangePasswordRequest r) {
        if (!encoder.matches(r.currentPassword(), u.getPassword()))
            throw new IllegalArgumentException("Current password is incorrect");
        u.setPassword(encoder.encode(r.newPassword()));
        users.save(u);
    }

    public UserResponse profile(User u) {
        return userMapper.toResponse(u);
    }

    private AuthResponse authResponse(User u) {
        return new AuthResponse(createToken(u), userMapper.toResponse(u));
    }

    private TokenResponse createToken(User u) {
        String a = jwt.issue(u.getEmail(), u.getRole().getName().name()), r = UUID.randomUUID().toString();
        var t = new RefreshToken();
        t.setToken(r);
        t.setUser(u);
        t.setExpiresAt(Instant.now().plusMillis(refreshMillis));
        tokens.save(t);
        return new TokenResponse(a, r, "Bearer", jwt.expiry());
    }

    private Role.RoleName resolveRole(String role) {
        if (role == null || "INVESTIGATOR".equalsIgnoreCase(role)) return Role.RoleName.INVESTIGATOR;
        if ("ANALYST".equalsIgnoreCase(role)) return Role.RoleName.ANALYST;
        throw new IllegalArgumentException("Invalid role");
    }
}
