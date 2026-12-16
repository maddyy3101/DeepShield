package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos.AnalysisResponse;
import com.deepshield.dto.ApiDtos.ArtifactResponse;
import com.deepshield.dto.ApiDtos.HeatmapResponse;
import com.deepshield.dto.ApiDtos.UserResponse;
import com.deepshield.dto.ApiDtos.VideoResponse;
import com.deepshield.entity.AnalysisResult;
import com.deepshield.entity.Artifact;
import com.deepshield.entity.Heatmap;
import com.deepshield.entity.User;
import com.deepshield.entity.Video;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Runtime mappers kept in source so IDE builds do not depend on generated classes. */
@Configuration
public class DefaultMappers {
    @Bean
    UserMapper userMapper() {
        return user -> user == null ? null : new UserResponse(user.getId(), user.getName(), user.getEmail(),
                user.getDesignation(), user.getOrganization(), user.getRole().getName().name(),
                user.getStatus().name(), user.getCreatedAt());
    }

    @Bean
    VideoMapper videoMapper() {
        return video -> video == null ? null : new VideoResponse(video.getId(), video.getVideoName(),
                video.getOriginalFileName(), video.getFileSize(), video.getFileHash(), video.getStatus().name(),
                video.getAnalysisStatus().name(), video.getUploadTime(), video.getMediaType().name());
    }

    @Bean
    ArtifactMapper artifactMapper() {
        return artifact -> artifact == null ? null : new ArtifactResponse(artifact.getType().name(),
                artifact.isDetected(), artifact.getConfidence(), artifact.getRemarks());
    }

    @Bean
    HeatmapMapper heatmapMapper() {
        return heatmap -> heatmap == null ? null : new HeatmapResponse(heatmap.getFrameNumber(),
                heatmap.getImagePath(), heatmap.getDescription());
    }

    @Bean
    AnalysisResultMapper analysisResultMapper() {
        return (analysis, artifacts, heatmaps) -> toAnalysisResponse(analysis, artifacts, heatmaps);
    }

    private AnalysisResponse toAnalysisResponse(AnalysisResult analysis, List<ArtifactResponse> artifacts,
            List<HeatmapResponse> heatmaps) {
        if (analysis == null) return null;
        return new AnalysisResponse(analysis.getId(), analysis.getVideo().getId(), analysis.getPrediction().name(),
                analysis.getConfidence(), analysis.getProcessingTime(), analysis.getModelVersion(), analysis.getCreatedAt(),
                artifacts, heatmaps);
    }
}
