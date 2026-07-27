package com.deepshield.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "audit_logs")
@Getter
@Setter
@NoArgsConstructor
public class AuditLog {
    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;
    @Column(nullable = false)
    private String action;
    private String resourceType;
    private String resourceId;
    private String ipAddress;
    @Column(length = 500)
    private String browser;
    @Column(nullable = false)
    private Instant createdAt;

    @PrePersist
    void init() {
        id = UUID.randomUUID();
        createdAt = Instant.now();
    }
}
