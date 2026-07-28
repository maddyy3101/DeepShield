package com.deepshield.service;

import com.deepshield.dto.ApiDtos.DashboardResponse;
import com.deepshield.entity.AnalysisResult;
import com.deepshield.entity.Artifact;
import com.deepshield.entity.Video;
import com.deepshield.repository.AnalysisResultRepository;
import com.deepshield.repository.ArtifactRepository;
import com.deepshield.repository.VideoRepository;
import java.time.YearMonth;
import java.time.ZoneOffset;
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
        // Keep this aggregation database-agnostic: the development profile uses H2,
        // while production uses PostgreSQL, whose date-format SQL differs.
        var recentVideos = videoService.list().stream().limit(10).toList();
        Map<String, Long> monthlyStatistics = new LinkedHashMap<>();
        videoService.list().stream()
                .filter(video -> video.uploadTime() != null)
                .filter(video -> !video.uploadTime().isBefore(
                        YearMonth.now(ZoneOffset.UTC).minusMonths(11).atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC)))
                .forEach(video -> monthlyStatistics.merge(
                        YearMonth.from(video.uploadTime().atOffset(ZoneOffset.UTC)).toString(), 1L, Long::sum));
        return new DashboardResponse(
                videoRepository.count(),
                analysisResultRepository.countByPrediction(AnalysisResult.Prediction.REAL),
                analysisResultRepository.countByPrediction(AnalysisResult.Prediction.FAKE),
                videoRepository.countByAnalysisStatus(Video.AnalysisStatus.PENDING),
                java.util.Optional.ofNullable(analysisResultRepository.averageConfidence()).orElse(0D),
                recentVideos,
                artifactFrequency,
                monthlyStatistics);
    }
}
