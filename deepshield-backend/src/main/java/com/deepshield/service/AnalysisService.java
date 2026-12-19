package com.deepshield.service;

import com.deepshield.client.*;
import com.deepshield.dto.ApiDtos.*;
import com.deepshield.entity.*;
import com.deepshield.exception.Exceptions.*;
import com.deepshield.mapper.AnalysisResultMapper;
import com.deepshield.mapper.ArtifactMapper;
import com.deepshield.mapper.HeatmapMapper;
import com.deepshield.repository.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.file.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AnalysisService {
    private static final Map<Artifact.Type, String> PHOTO_SIGNALS = Map.of(
            Artifact.Type.LIGHTING, "lighting", Artifact.Type.FACE_BLENDING, "blending",
            Artifact.Type.FREQUENCY, "fft");
    private static final String PHOTO_SIGNAL_REMARKS =
            "Visual measurement from the analysed face crops. Independent of the classifier verdict.";


    private final VideoService videoService;
    private final AnalysisResultRepository results;
    private final ArtifactRepository artifacts;
    private final HeatmapRepository heatmaps;
    private final InferenceClient client;
    private final AnalysisResultMapper analysisResultMapper;
    private final ArtifactMapper artifactMapper;
    private final HeatmapMapper heatmapMapper;
    private final AuditService auditService;
    private final ObjectMapper json;

    @Transactional
    public AnalysisResponse analyze(UUID videoId, User user, String ipAddress, String userAgent, String requestId) {
        var v = videoService.getOwned(videoId, user);
        v.setAnalysisStatus(Video.AnalysisStatus.PROCESSING);
        long start = System.currentTimeMillis();
        try {
            Path file = Paths.get(v.getFilePath());
            boolean image = v.getMediaType() == Video.MediaType.IMAGE;
            String inferenceRequestId = progressId(videoId, requestId);
            InferenceDtos.Response response = image
                    ? client.analyzeImage(file, inferenceRequestId)
                    : client.analyze(file, inferenceRequestId);
            var r = new AnalysisResult();
            r.setVideo(v);
            r.setPrediction(AnalysisResult.Prediction.valueOf(response.prediction().toUpperCase()));
            r.setConfidence(response.confidence());
            r.setProcessingTime(System.currentTimeMillis() - start);
            r.setModelVersion(response.modelVersion());
            r.setMetrics(serializeMetrics(response.metrics()));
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
                    a.setRemarks(image
                            ? PHOTO_SIGNAL_REMARKS
                            : "Deterministic visual signal from the analysed frames; dedicated artifact classifier is not trained.");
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

    public InferenceDtos.Progress progress(UUID videoId, User user, String requestId) {
        videoService.getOwned(videoId, user);
        return client.progress(progressId(videoId, requestId));
    }

    private String progressId(UUID videoId, String requestId) {
        return videoId + "-" + requestId;
    }

    @Transactional
    public List<ArtifactResponse> calculatePhotoMetrics(UUID videoId, User user) {
        var video = videoService.getOwned(videoId, user);
        if (video.getMediaType() != Video.MediaType.IMAGE) {
            throw new IllegalArgumentException("Visual measurements are only available for photos");
        }

        // A second tab may request the same backfill. Recheck the saved scores under the report lock.
        var result = results.lockByVideoId(videoId)
                .orElseThrow(() -> new IllegalArgumentException("No analysis found for this photo"));
        var saved = new EnumMap<Artifact.Type, Artifact>(Artifact.Type.class);
        artifacts.findByAnalysisResultId(result.getId()).forEach(artifact -> saved.put(artifact.getType(), artifact));

        var missing = PHOTO_SIGNALS.keySet().stream()
                .filter(type -> !saved.containsKey(type) || saved.get(type).getConfidence() == null)
                .toList();
        if (!missing.isEmpty()) {
            var measurements = client.measurePhoto(Path.of(video.getFilePath()));
            var scores = measurements == null ? null : measurements.artifactScores();
            if (scores == null || missing.stream().anyMatch(type -> !validScore(scores.get(PHOTO_SIGNALS.get(type))))) {
                throw new AnalysisFailedException("Inference service returned incomplete photo measurements", null);
            }
            for (Artifact.Type type : missing) {
                var artifact = saved.computeIfAbsent(type, ignored -> new Artifact());
                double score = scores.get(PHOTO_SIGNALS.get(type));
                artifact.setAnalysisResult(result);
                artifact.setType(type);
                artifact.setConfidence(score);
                artifact.setDetected(score >= 0.5);
                artifact.setRemarks(PHOTO_SIGNAL_REMARKS);
                artifacts.save(artifact);
            }
        }
        return saved.values().stream().map(artifactMapper::toResponse).toList();
    }

    private static boolean validScore(Double score) {
        return score != null && Double.isFinite(score) && score >= 0 && score <= 1;
    }

    private String serializeMetrics(Map<String, Object> metrics) {
        try {
            return metrics == null ? "{}" : json.writeValueAsString(metrics);
        } catch (JsonProcessingException e) {
            throw new AnalysisFailedException("Could not record analysis metrics", e);
        }
    }

    @Transactional(readOnly = true)
    public ReportData getForReport(UUID id, User user) {
        var result = findReport(id);
        var video = videoService.getOwned(result.getVideo().getId(), user);
        return new ReportData(video, toResponse(result));
    }

    public record ReportData(Video video, AnalysisResponse response) {}

    @Transactional(readOnly = true)
    public String getHeatmapPath(UUID analysisId, int index, User user) {
        var result = findReport(analysisId);
        videoService.getOwned(result.getVideo().getId(), user);
        var images = heatmaps.findByAnalysisResultIdOrderByFrameNumberAscIdAsc(analysisId);
        if (index < 0 || index >= images.size()) {
            throw new VideoNotFoundException();
        }
        return images.get(index).getImagePath();
    }

    private AnalysisResult findReport(UUID analysisId) {
        return results.findById(analysisId).orElseThrow(VideoNotFoundException::new);
    }

    /** Returns the analysis for a given video ID (used by GET /api/videos/{id}/analysis). */
    @Transactional(readOnly = true)
    public AnalysisResponse getByVideoId(UUID videoId, User user) {
        videoService.getOwned(videoId, user);
        return toResponse(results.findByVideoId(videoId)
                .orElseThrow(() -> new AnalysisNotFoundException("No analysis found for this video")));
    }

    private AnalysisResponse toResponse(AnalysisResult analysis) {
        var artifactResponses = artifacts.findByAnalysisResultId(analysis.getId()).stream()
                .map(artifactMapper::toResponse)
                .toList();
        var heatmapResponses = heatmaps.findByAnalysisResultIdOrderByFrameNumberAscIdAsc(analysis.getId()).stream()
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
