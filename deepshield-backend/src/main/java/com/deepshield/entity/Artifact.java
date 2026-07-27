package com.deepshield.entity;

import jakarta.persistence.*;
import lombok.*;
import java.util.*;

@Entity
@Table(name = "artifacts")
@Getter
@Setter
@NoArgsConstructor
public class Artifact {
    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analysis_result_id", nullable = false)
    private AnalysisResult analysisResult;
    @Enumerated(EnumType.STRING)
    private Type type;
    private boolean detected;
    private Double confidence;
    @Column(columnDefinition = "TEXT")
    private String remarks;

    public enum Type {
        LIGHTING, FACE_BLENDING, FREQUENCY, EYE_BLINK, HEAD_POSE, TEXTURE_MISMATCH
    }

    @PrePersist
    void init() {
        id = UUID.randomUUID();
    }
}
