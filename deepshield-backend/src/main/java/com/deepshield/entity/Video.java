package com.deepshield.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "videos")
@Getter
@Setter
@NoArgsConstructor
public class Video {
    @Id
    private UUID id;
    @Column(nullable = false)
    private String videoName;
    @Column(nullable = false)
    private String originalFileName;
    @Column(nullable = false, length = 1000)
    private String filePath;
    @Column(nullable = false, unique = true, length = 64)
    private String fileHash;
    private long fileSize;
    private Double duration;
    private Double fps;
    private String resolution;
    @Column(nullable = false)
    private Instant uploadTime;
    @Enumerated(EnumType.STRING)
    private Status status = Status.UPLOADED;
    @Enumerated(EnumType.STRING)
    private AnalysisStatus analysisStatus = AnalysisStatus.PENDING;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by", nullable = false)
    private User uploadedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "media_type", nullable = false, length = 10)
    private MediaType mediaType = MediaType.VIDEO;

    public enum MediaType {
        VIDEO, IMAGE
    }

    public enum Status {
        UPLOADED, DELETED
    }

    public enum AnalysisStatus {
        PENDING, PROCESSING, COMPLETED, FAILED
    }

    @PrePersist
    void init() {
        id = UUID.randomUUID();
        uploadTime = Instant.now();
    }
}
