package com.deepshield.service;

import com.deepshield.dto.ApiDtos.*;
import com.deepshield.entity.*;
import com.deepshield.mapper.UserMapper;
import com.deepshield.repository.*;
import com.deepshield.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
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

    @Transactional
    public AuthResponse login(LoginRequest r, String ipAddress, String userAgent) {
        var u = users.findByEmailIgnoreCaseForUpdate(r.email())
                .orElseThrow(() -> new IllegalArgumentException("Invalid credentials"));
        if (!encoder.matches(r.password(), u.getPassword()) || u.getStatus() != User.Status.ACTIVE)
            throw new IllegalArgumentException("Invalid credentials");
        auditService.log(u, "LOGIN", ipAddress, userAgent);
        return authResponse(u);
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public TokenResponse refresh(String raw) {
        // Serialize session changes for the account before reading the token's current state.
        var user = tokens.findUserIdByToken(raw).flatMap(users::findByIdForUpdate)
                .orElseThrow(InvalidRefreshTokenException::new);
        var t = tokens.findByToken(raw).orElseThrow(InvalidRefreshTokenException::new);
        if (t.isRevoked()) {
            tokens.revokeAllByUser(user);
            throw new InvalidRefreshTokenException();
        }
        if (!t.getExpiresAt().isAfter(Instant.now()) || user.getStatus() != User.Status.ACTIVE) {
            throw new InvalidRefreshTokenException();
        }
        t.setRevoked(true);
        return createToken(user);
    }

    @Transactional
    public void logout(String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        tokens.findUserIdByToken(raw).flatMap(users::findByIdForUpdate)
                .flatMap(user -> tokens.findByToken(raw)).ifPresent(token -> token.setRevoked(true));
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
        var u = resetTokens.findUserIdByToken(token).flatMap(users::findByIdForUpdate)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired reset token"));
        var prt = resetTokens.findByTokenAndUsedFalse(token)
                .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired reset token"));
        prt.setUsed(true);
        u.setPassword(encoder.encode(newPassword));
        tokens.revokeAllByUser(u);
    }

    @Transactional
    public UserResponse updateProfile(User u, UpdateProfileRequest r) {
        if (r.name() != null && !r.name().isBlank()) u.setName(r.name());
        if (r.designation() != null) u.setDesignation(r.designation());
        if (r.organization() != null) u.setOrganization(r.organization());
        return userMapper.toResponse(users.save(u));
    }

    @Transactional
    public void changePassword(User principal, ChangePasswordRequest r) {
        var u = users.findByIdForUpdate(principal.getId())
                .orElseThrow(() -> new IllegalArgumentException("Current password is incorrect"));
        if (!encoder.matches(r.currentPassword(), u.getPassword()))
            throw new IllegalArgumentException("Current password is incorrect");
        u.setPassword(encoder.encode(r.newPassword()));
        tokens.revokeAllByUser(u);
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void cleanUpTokens() {
        Instant now = Instant.now();
        tokens.deleteExpired(now);
        resetTokens.deleteExpiredOrUsed(now);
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

    private static final class InvalidRefreshTokenException extends IllegalArgumentException {
        private InvalidRefreshTokenException() {
            super("Invalid refresh token");
        }
    }
}
