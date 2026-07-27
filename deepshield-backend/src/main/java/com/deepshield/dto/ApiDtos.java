package com.deepshield.dto;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;

public final class ApiDtos {
    private ApiDtos() {
    }

    public record RegisterRequest(@NotBlank String name, @Email @NotBlank String email,
            @NotBlank @Size(min = 8, max = 128) String password, String designation, String organization, String role) {
    }

    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {
    }

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    public record TokenResponse(String accessToken, String refreshToken, String tokenType, Instant expiresAt) {
    }

    public record UserResponse(UUID id, String name, String email, String designation, String organization, String role,
            String status, Instant createdAt) {
    }

    public record VideoResponse(UUID id, String videoName, String originalFileName, long fileSize, String fileHash,
            String status, String analysisStatus, Instant uploadTime) {
    }

    public record ArtifactResponse(String type, boolean detected, Double confidence, String remarks) {
    }

    public record HeatmapResponse(int frameNumber, String imagePath, String description) {
    }

    public record AnalysisResponse(UUID id, UUID videoId, String prediction, double confidence, Long processingTime,
            String modelVersion, Instant createdAt, List<ArtifactResponse> artifacts, List<HeatmapResponse> heatmaps) {
    }

    public record MonthlyStatDto(String month, long uploads) {
    }

    public record AuditLogResponse(UUID id, UUID userId, String action, String resourceType, String resourceId,
            String ipAddress, String browser, Instant createdAt) {
    }

    public record DashboardResponse(long totalVideos, long realVideos, long fakeVideos, long pendingAnalysis,
            double averageConfidence, List<VideoResponse> recentUploads, Map<String, Long> artifactFrequency,
            List<MonthlyStatDto> monthlyStatistics) {
    }
}
