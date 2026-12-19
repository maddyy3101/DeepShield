package com.deepshield.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "reports")
@Getter
@Setter
@NoArgsConstructor
public class Report {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analysis_result_id", nullable = false, unique = true)
    private AnalysisResult analysisResult;

    @Column(nullable = false, length = 1000)
    private String filePath;

    @Column(nullable = false)
    private Instant generatedAt;

    @Column(length = 64)
    private String sha256;

    private Long byteSize;
}
