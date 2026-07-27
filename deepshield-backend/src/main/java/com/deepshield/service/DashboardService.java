package com.deepshield.service;

import com.deepshield.dto.ApiDtos.DashboardResponse;
import com.deepshield.entity.AnalysisResult;
import com.deepshield.entity.Artifact;
import com.deepshield.entity.Video;
import com.deepshield.repository.AnalysisResultRepository;
import com.deepshield.repository.ArtifactRepository;
import com.deepshield.repository.VideoRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Calculates read-only dashboard aggregates. */
@Service
@RequiredArgsConstructor
public class DashboardService {
    private final VideoRepository videoRepository;
    private final AnalysisResultRepository analysisResultRepository;
    private final ArtifactRepository artifactRepository;
    private final VideoService videoService;

    /** Returns the current video and analysis statistics. */
    public DashboardResponse getDashboard() {
        Map<String, Long> artifactFrequency = new LinkedHashMap<>();
        for (Object[] row : artifactRepository.countDetectedByType()) {
            artifactFrequency.put(((Artifact.Type) row[0]).name(), ((Number) row[1]).longValue());
        }
        Map<String, Long> monthlyStatistics = new LinkedHashMap<>();
        for (Object[] row : videoRepository.countUploadsByMonth()) {
            monthlyStatistics.put((String) row[0], ((Number) row[1]).longValue());
        }
        return new DashboardResponse(
                videoRepository.count(),
                analysisResultRepository.countByPrediction(AnalysisResult.Prediction.REAL),
                analysisResultRepository.countByPrediction(AnalysisResult.Prediction.FAKE),
                videoRepository.countByAnalysisStatus(Video.AnalysisStatus.PENDING),
                java.util.Optional.ofNullable(analysisResultRepository.averageConfidence()).orElse(0D),
                videoService.list().stream().limit(10).toList(),
                artifactFrequency,
                monthlyStatistics);
    }
}
