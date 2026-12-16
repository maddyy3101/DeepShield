package com.deepshield.service;

import com.deepshield.client.*;
import com.deepshield.dto.ApiDtos.*;
import com.deepshield.entity.*;
import com.deepshield.exception.Exceptions.*;
import com.deepshield.mapper.AnalysisResultMapper;
import com.deepshield.mapper.ArtifactMapper;
import com.deepshield.mapper.HeatmapMapper;
import com.deepshield.repository.*;
import lombok.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.file.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AnalysisService {
    private final VideoService videoService;
    private final AnalysisResultRepository results;
    private final ArtifactRepository artifacts;
    private final HeatmapRepository heatmaps;
    private final InferenceClient client;
    private final AnalysisResultMapper analysisResultMapper;
    private final ArtifactMapper artifactMapper;
    private final HeatmapMapper heatmapMapper;
    private final AuditService auditService;

    @Transactional
    public AnalysisResponse analyze(UUID videoId, User user, String ipAddress, String userAgent, String requestId) {
        var v = videoService.get(videoId);
        v.setAnalysisStatus(Video.AnalysisStatus.PROCESSING);
        long start = System.currentTimeMillis();
        try {
            Path file = Paths.get(v.getFilePath());
            InferenceDtos.Response response = v.getMediaType() == Video.MediaType.IMAGE
                    ? client.analyzeImage(file, requestId)
                    : client.analyze(file, requestId);
            var r = new AnalysisResult();
            r.setVideo(v);
            r.setPrediction(AnalysisResult.Prediction.valueOf(response.prediction().toUpperCase()));
            r.setConfidence(response.confidence());
            r.setProcessingTime(System.currentTimeMillis() - start);
            r.setModelVersion(response.modelVersion());
            r.setMetrics(response.metrics() == null ? "{}" : response.metrics().toString());
            r = results.save(r);
            persistHeatmaps(r, response.heatmapImages(), response.suspiciousFrames(), response.metrics());
            if (response.artifacts() != null)
                for (Map.Entry<String, Boolean> artifact : response.artifacts().entrySet()) {
                    var a = new Artifact();
                    a.setAnalysisResult(r);
                    try {
                        a.setType(Artifact.Type.valueOf(artifact.getKey().replace("lighting", "LIGHTING")
                                .replace("blending", "FACE_BLENDING").replace("fft", "FREQUENCY")
                                .replace("eyeBlink", "EYE_BLINK").replace("headPose", "HEAD_POSE").toUpperCase()));
                    } catch (Exception ignored) {
                        continue;
                    }
                    a.setDetected(artifact.getValue());
                    Double signal = nestedMetric(response.metrics(), "artifactScores", artifact.getKey());
                    a.setConfidence(signal);
                    a.setRemarks("Deterministic visual signal from the analysed frames; dedicated artifact classifier is not trained.");
                    artifacts.save(a);
                }
            v.setAnalysisStatus(Video.AnalysisStatus.COMPLETED);
            auditService.log(user, "ANALYSIS", "VIDEO", videoId, ipAddress, userAgent);
            return toResponse(r);
        } catch (RuntimeException e) {
            v.setAnalysisStatus(Video.AnalysisStatus.FAILED);
            throw e;
        }
    }

    public AnalysisResponse get(UUID id) {
        return toResponse(results.findById(id).orElseThrow(() -> new IllegalArgumentException("Analysis not found")));
    }

    /** Returns the analysis for a given video ID (used by GET /api/videos/{id}/analysis). */
    public AnalysisResponse getByVideoId(UUID videoId) {
        return toResponse(results.findByVideoId(videoId)
                .orElseThrow(() -> new IllegalArgumentException("No analysis found for this video")));
    }

    private AnalysisResponse toResponse(AnalysisResult analysis) {
        var artifactResponses = artifacts.findByAnalysisResultId(analysis.getId()).stream()
                .map(artifactMapper::toResponse)
                .toList();
        var heatmapResponses = heatmaps.findByAnalysisResultId(analysis.getId()).stream()
                .map(heatmapMapper::toResponse)
                .toList();
        return analysisResultMapper.toResponse(analysis, artifactResponses, heatmapResponses);
    }

    /** Stores inference image paths with their matching source frame numbers. */
    private void persistHeatmaps(AnalysisResult analysis, List<String> imagePaths, List<Integer> suspiciousFrames,
                                 Map<String, Object> metrics) {
        if (imagePaths == null || imagePaths.isEmpty()) return;
        for (int index = 0; index < imagePaths.size(); index++) {
            var heatmap = new Heatmap();
            heatmap.setAnalysisResult(analysis);
            heatmap.setImagePath(imagePaths.get(index));
            int frameNumber = suspiciousFrames != null && index < suspiciousFrames.size()
                    ? suspiciousFrames.get(index) : 0;
            heatmap.setFrameNumber(frameNumber);
            Double score = nestedMetric(metrics, "frameScores", String.valueOf(frameNumber));
            if (score != null) {
                heatmap.setDescription(String.format(Locale.ROOT,
                        "{\"score\":%.6f}", score));
            }
            heatmaps.save(heatmap);
        }
    }

    @SuppressWarnings("unchecked")
    private Double nestedMetric(Map<String, Object> metrics, String group, String key) {
        if (metrics == null || !(metrics.get(group) instanceof Map<?, ?> values)) return null;
        Object value = values.get(key);
        return value instanceof Number number ? number.doubleValue() : null;
    }

}
