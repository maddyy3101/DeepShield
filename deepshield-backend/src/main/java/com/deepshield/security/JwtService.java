package com.deepshield.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.nio.charset.*;
import java.time.*;
import java.util.*;
import javax.crypto.SecretKey;

@Service
public class JwtService {
    private final SecretKey key;
    private final long access;

    public JwtService(@Value("${app.jwt.secret}") String s, @Value("${app.jwt.access-expiration}") long a) {
        key = Keys.hmacShaKeyFor(s.getBytes(StandardCharsets.UTF_8));
        access = a;
    }

    public String issue(String email, String role) {
        return Jwts.builder().subject(email).claim("role", role).issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + access)).signWith(key).compact();
    }

    public String subject(String t) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(t).getPayload().getSubject();
    }

    public boolean valid(String t) {
        try {
            subject(t);
            return true;
        } catch (JwtException e) {
            return false;
        }
    }

    public Instant expiry() {
        return Instant.now().plusMillis(access);
    }
}
