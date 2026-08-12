package com.deepshield.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.deepshield.client.InferenceClient;
import com.deepshield.entity.User;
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
}
