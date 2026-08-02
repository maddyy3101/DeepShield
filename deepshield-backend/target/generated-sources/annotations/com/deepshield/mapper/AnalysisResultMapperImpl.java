package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos;
import com.deepshield.entity.AnalysisResult;
import com.deepshield.entity.Video;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-07-31T09:24:13+0530",
    comments = "version: 1.6.2, compiler: Eclipse JDT (IDE) 3.46.100.v20260624-0231, environment: Java 21.0.11 (Eclipse Adoptium)"
)
@Component
public class AnalysisResultMapperImpl implements AnalysisResultMapper {

    @Override
    public ApiDtos.AnalysisResponse toResponse(AnalysisResult analysis, List<ApiDtos.ArtifactResponse> artifacts, List<ApiDtos.HeatmapResponse> heatmaps) {
        if ( analysis == null && artifacts == null && heatmaps == null ) {
            return null;
        }

        UUID videoId = null;
        UUID id = null;
        double confidence = 0.0d;
        Long processingTime = null;
        String modelVersion = null;
        Instant createdAt = null;
        if ( analysis != null ) {
            videoId = analysisVideoId( analysis );
            id = analysis.getId();
            confidence = analysis.getConfidence();
            processingTime = analysis.getProcessingTime();
            modelVersion = analysis.getModelVersion();
            createdAt = analysis.getCreatedAt();
        }
        List<ApiDtos.ArtifactResponse> artifacts1 = null;
        List<ApiDtos.ArtifactResponse> list = artifacts;
        if ( list != null ) {
            artifacts1 = new ArrayList<ApiDtos.ArtifactResponse>( list );
        }
        List<ApiDtos.HeatmapResponse> heatmaps1 = null;
        List<ApiDtos.HeatmapResponse> list1 = heatmaps;
        if ( list1 != null ) {
            heatmaps1 = new ArrayList<ApiDtos.HeatmapResponse>( list1 );
        }

        String prediction = analysis.getPrediction().name();

        ApiDtos.AnalysisResponse analysisResponse = new ApiDtos.AnalysisResponse( id, videoId, prediction, confidence, processingTime, modelVersion, createdAt, artifacts1, heatmaps1 );

        return analysisResponse;
    }

    private UUID analysisVideoId(AnalysisResult analysisResult) {
        Video video = analysisResult.getVideo();
        if ( video == null ) {
            return null;
        }
        return video.getId();
    }
}
