package com.deepshield.entity;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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
    @Column(columnDefinition = "TEXT")
    private String metrics;
    @Column(nullable = false)
    private Instant createdAt;

    public enum Prediction {
        REAL, FAKE, INCONCLUSIVE
    }

    public Map<String, Object> metricsAsMap(ObjectMapper json) {
        if (metrics == null || metrics.isBlank()) return Map.of();
        try {
            Map<String, Object> values = json.readValue(metrics, new TypeReference<>() {});
            return values == null ? Map.of() : values;
        } catch (JsonProcessingException e) {
            return Map.of();
        }
    }

    @PrePersist
    void init() {
        id = UUID.randomUUID();
        createdAt = Instant.now();
    }
}
