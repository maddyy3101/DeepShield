package com.deepshield.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import com.deepshield.client.InferenceClient;
import com.deepshield.client.InferenceDtos;
import com.deepshield.entity.User;
import com.deepshield.entity.Video;
import com.deepshield.entity.Heatmap;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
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
    @InjectMocks private AnalysisService analysisService;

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
        var response = new InferenceDtos.Response("FAKE", 0.8,
                List.of("heatmaps/id/face_0000.png", "heatmaps/id/face_0001.png"),
                List.of(0, 1), Map.of(), Map.of("frameScores", Map.of("0", 0.8, "1", 0.3)), "model");
        Path path = Path.of("sample");
        if (type == Video.MediaType.IMAGE) {
            when(inferenceClient.analyzeImage(path, "request")).thenReturn(response);
        } else {
            when(inferenceClient.analyze(path, "request")).thenReturn(response);
        }
        when(analysisResultRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        analysisService.analyze(id, new User(), "127.0.0.1", "JUnit", "request");

        verify(artifactRepository, times(0)).save(any());
        var saved = ArgumentCaptor.forClass(Heatmap.class);
        verify(heatmapRepository, times(2)).save(saved.capture());
        for (int index = 0; index < 2; index++) {
            assertEquals(index, saved.getAllValues().get(index).getFrameNumber());
            assertEquals(response.heatmapImages().get(index), saved.getAllValues().get(index).getImagePath());
        }
        assertEquals("{\"score\":0.800000}", saved.getAllValues().get(0).getDescription());
        assertEquals("{\"score\":0.300000}", saved.getAllValues().get(1).getDescription());
    }
}
