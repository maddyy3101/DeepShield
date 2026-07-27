package com.deepshield.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "password_reset_tokens")
@Getter
@Setter
@NoArgsConstructor
public class PasswordResetToken {
    @Id
    private UUID id;
    @Column(nullable = false, unique = true, length = 500)
    private String token;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @Column(nullable = false)
    private Instant expiresAt;
    private boolean used;
    @Column(nullable = false)
    private Instant createdAt;

    @PrePersist
    void init() {
        id = UUID.randomUUID();
        createdAt = Instant.now();
    }
}
