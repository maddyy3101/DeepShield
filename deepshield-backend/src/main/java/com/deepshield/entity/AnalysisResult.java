package com.deepshield.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "analysis_results")
@Getter
@Setter
@NoArgsConstructor
public class AnalysisResult {
    @Id
    private UUID id;
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "video_id", nullable = false)
    private Video video;
    @Enumerated(EnumType.STRING)
    private Prediction prediction;
    private double confidence;
    private Long processingTime;
    private String modelVersion;
    @Column(columnDefinition = "jsonb")
    private String metrics;
    @Column(nullable = false)
    private Instant createdAt;

    public enum Prediction {
        REAL, FAKE, INCONCLUSIVE
    }

    @PrePersist
    void init() {
        id = UUID.randomUUID();
        createdAt = Instant.now();
    }
}
