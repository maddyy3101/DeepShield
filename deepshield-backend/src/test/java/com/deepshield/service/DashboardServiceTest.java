package com.deepshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import com.deepshield.entity.AnalysisResult;
import com.deepshield.repository.AnalysisResultRepository;
import com.deepshield.repository.ArtifactRepository;
import com.deepshield.repository.VideoRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {
    @Mock
    private VideoRepository videoRepository;
    @Mock
    private AnalysisResultRepository analysisResultRepository;
    @Mock
    private ArtifactRepository artifactRepository;
    @Mock
    private VideoService videoService;
    @InjectMocks
    private DashboardService dashboardService;

    @Test
    void dashboardUsesPersistedAggregates() {
        when(videoRepository.count()).thenReturn(3L);
        when(analysisResultRepository.countByPrediction(AnalysisResult.Prediction.REAL)).thenReturn(1L);
        when(analysisResultRepository.countByPrediction(AnalysisResult.Prediction.FAKE)).thenReturn(2L);
        when(analysisResultRepository.averageConfidence()).thenReturn(89.5D);
        when(artifactRepository.countDetectedByType()).thenReturn(List.of());
        when(videoRepository.countUploadsByMonth()).thenReturn(List.of());
        when(videoService.list()).thenReturn(List.of());

        assertEquals(3L, dashboardService.getDashboard().totalVideos());
        assertEquals(89.5D, dashboardService.getDashboard().averageConfidence());
    }
}
