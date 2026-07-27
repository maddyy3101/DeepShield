package com.deepshield.entity;

import jakarta.persistence.*;
import lombok.*;
import java.util.*;

@Entity
@Table(name = "heatmaps")
@Getter
@Setter
@NoArgsConstructor
public class Heatmap {
    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analysis_result_id", nullable = false)
    private AnalysisResult analysisResult;
    private int frameNumber;
    @Column(nullable = false, length = 1000)
    private String imagePath;
    @Column(columnDefinition = "TEXT")
    private String description;

    @PrePersist
    void init() {
        id = UUID.randomUUID();
    }
}
