package com.deepshield.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import java.nio.charset.*;
import java.time.*;
import java.util.*;
import javax.crypto.SecretKey;

@Service
@Slf4j
public class JwtService {
    private final SecretKey key;
    private final long access;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.access-expiration}") long access,
                      Environment environment) {
        byte[] secretBytes = secret.isBlank() ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length >= 32) {
            key = Keys.hmacShaKeyFor(secretBytes);
        } else if (secretBytes.length == 0 && environment.getActiveProfiles().length == 0) {
            key = Jwts.SIG.HS256.key().build();
            log.warn("JWT_SECRET is unset. Using a temporary signing key; tokens will not survive a restart.");
        } else {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes.");
        }
        this.access = access;
    }

    public String issue(String email, String role) {
        return Jwts.builder().subject(email).claim("role", role).issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + access)).signWith(key).compact();
    }

    public String subject(String t) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(t).getPayload().getSubject();
    }

    public boolean valid(String t) {
        return validSubject(t).isPresent();
    }

    Optional<String> validSubject(String t) {
        try {
            return Optional.ofNullable(subject(t));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public Instant expiry() {
        return Instant.now().plusMillis(access);
    }
}
