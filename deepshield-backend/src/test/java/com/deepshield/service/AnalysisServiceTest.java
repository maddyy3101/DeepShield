package com.deepshield.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import com.deepshield.client.InferenceClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.deepshield.client.InferenceDtos;
import com.deepshield.dto.ApiDtos.ArtifactResponse;
import com.deepshield.entity.AnalysisResult;
import com.deepshield.entity.Artifact;
import com.deepshield.entity.User;
import com.deepshield.entity.Video;
import com.deepshield.entity.Heatmap;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.deepshield.exception.Exceptions.VideoNotFoundException;
import com.deepshield.mapper.AnalysisResultMapper;
import com.deepshield.mapper.ArtifactMapper;
import com.deepshield.mapper.HeatmapMapper;
import com.deepshield.repository.AnalysisResultRepository;
import com.deepshield.repository.ArtifactRepository;
import com.deepshield.repository.HeatmapRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AnalysisServiceTest {
    @Mock private VideoService videoService;
    @Mock private AnalysisResultRepository analysisResultRepository;
    @Mock private ArtifactRepository artifactRepository;
    @Mock private HeatmapRepository heatmapRepository;
    @Mock private InferenceClient inferenceClient;
    @Mock private AnalysisResultMapper analysisResultMapper;
    @Mock private ArtifactMapper artifactMapper;
    @Mock private HeatmapMapper heatmapMapper;
    @Mock private AuditService auditService;
    @Spy private ObjectMapper json = new ObjectMapper();
    @InjectMocks private AnalysisService analysisService;

    @Test
    void legacyMetricsAreTreatedAsUnrecorded() {
        var result = new AnalysisResult();
        result.setMetrics("{a=1}");
        assertEquals(Map.of(), result.metricsAsMap(json));
    }

    @Test
    void analyzePropagatesMissingVideo() {
        UUID id = UUID.randomUUID();
        when(videoService.get(id)).thenThrow(new VideoNotFoundException());

        assertThrows(VideoNotFoundException.class,
                () -> analysisService.analyze(id, new User(), "127.0.0.1", "JUnit", "test-request"));
    }

    @ParameterizedTest
    @EnumSource(Video.MediaType.class)
    void routesByMediaTypeAndStoresFaceScores(Video.MediaType type) {
        UUID id = UUID.randomUUID();
        Video video = new Video();
        video.setMediaType(type);
        video.setFilePath("sample");
        when(videoService.get(id)).thenReturn(video);
        var signals = type == Video.MediaType.IMAGE ? Map.of("lighting", true, "blending", false, "fft", false)
                : Map.<String, Boolean>of();
        var response = new InferenceDtos.Response("FAKE", 0.8,
                List.of("heatmaps/id/face_0000.png", "heatmaps/id/face_0001.png"),
                List.of(0, 1), signals, Map.of("frameScores", Map.of("0", 0.8, "1", 0.3),
                        "artifactScores", Map.of("lighting", 0.6, "blending", 0.2, "fft", 0.4)), "model");
        Path path = Path.of("sample");
        if (type == Video.MediaType.IMAGE) {
            when(inferenceClient.analyzeImage(path, "request")).thenReturn(response);
        } else {
            when(inferenceClient.analyze(path, "request")).thenReturn(response);
        }
        when(analysisResultRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        analysisService.analyze(id, new User(), "127.0.0.1", "JUnit", "request");

        var savedAnalysis = ArgumentCaptor.forClass(AnalysisResult.class);
        verify(analysisResultRepository).save(savedAnalysis.capture());
        assertEquals(response.metrics(), savedAnalysis.getValue().metricsAsMap(json));

        var savedArtifacts = ArgumentCaptor.forClass(Artifact.class);
        verify(artifactRepository, times(signals.size())).save(savedArtifacts.capture());
        if (type == Video.MediaType.IMAGE) {
            var scores = new java.util.EnumMap<Artifact.Type, Double>(Artifact.Type.class);
            savedArtifacts.getAllValues().forEach(artifact -> scores.put(artifact.getType(), artifact.getConfidence()));
            assertEquals(Map.of(Artifact.Type.LIGHTING, 0.6, Artifact.Type.FACE_BLENDING, 0.2,
                    Artifact.Type.FREQUENCY, 0.4), scores);
        }
        var saved = ArgumentCaptor.forClass(Heatmap.class);
        verify(heatmapRepository, times(2)).save(saved.capture());
        for (int index = 0; index < 2; index++) {
            assertEquals(index, saved.getAllValues().get(index).getFrameNumber());
            assertEquals(response.heatmapImages().get(index), saved.getAllValues().get(index).getImagePath());
        }
        assertEquals("{\"score\":0.800000}", saved.getAllValues().get(0).getDescription());
        assertEquals("{\"score\":0.300000}", saved.getAllValues().get(1).getDescription());
    }

    @Test
    void backfillsOldPhotoOnceAndReturnsSavedMeasurementsOnRetry() {
        UUID videoId = UUID.randomUUID();
        UUID resultId = UUID.randomUUID();
        User uploader = new User();
        uploader.setId(UUID.randomUUID());
        Video photo = new Video();
        photo.setMediaType(Video.MediaType.IMAGE);
        photo.setUploadedBy(uploader);
        photo.setFilePath("photo.jpg");
        var oldReport = new AnalysisResult();
        oldReport.setId(resultId);
        oldReport.setPrediction(AnalysisResult.Prediction.REAL);
        oldReport.setConfidence(0.79);
        when(videoService.get(videoId)).thenReturn(photo);
        when(analysisResultRepository.lockByVideoId(videoId)).thenReturn(Optional.of(oldReport));
        var saved = new java.util.ArrayList<Artifact>();
        when(artifactRepository.findByAnalysisResultId(resultId)).thenReturn(saved);
        when(artifactRepository.save(any())).thenAnswer(invocation -> {
            Artifact artifact = invocation.getArgument(0);
            saved.add(artifact);
            return artifact;
        });
        when(inferenceClient.measurePhoto(Path.of("photo.jpg"))).thenReturn(new InferenceDtos.PhotoMeasurements(
                Map.of("lighting", 0.5, "blending", 0.2, "fft", 0.3)));
        when(artifactMapper.toResponse(any())).thenAnswer(invocation -> {
            Artifact artifact = invocation.getArgument(0);
            return new ArtifactResponse(artifact.getType().name(), artifact.isDetected(),
                    artifact.getConfidence(), artifact.getRemarks());
        });

        var calculated = analysisService.calculatePhotoMetrics(videoId, uploader);
        assertEquals(3, calculated.size());
        assertEquals(calculated, analysisService.calculatePhotoMetrics(videoId, uploader));
        assertEquals(0.79, oldReport.getConfidence());
        assertEquals(AnalysisResult.Prediction.REAL, oldReport.getPrediction());
        verify(inferenceClient).measurePhoto(Path.of("photo.jpg"));
        verify(artifactRepository, times(3)).save(any());
        verifyNoInteractions(heatmapRepository);
    }

    @Test
    void backfillDoesNotReadPhotoForAnotherUploader() {
        UUID videoId = UUID.randomUUID();
        User owner = new User();
        owner.setId(UUID.randomUUID());
        User otherUser = new User();
        otherUser.setId(UUID.randomUUID());
        Video photo = new Video();
        photo.setMediaType(Video.MediaType.IMAGE);
        photo.setUploadedBy(owner);
        when(videoService.get(videoId)).thenReturn(photo);

        assertThrows(VideoNotFoundException.class, () -> analysisService.calculatePhotoMetrics(videoId, otherUser));
        verifyNoInteractions(analysisResultRepository, inferenceClient);
    }
}
