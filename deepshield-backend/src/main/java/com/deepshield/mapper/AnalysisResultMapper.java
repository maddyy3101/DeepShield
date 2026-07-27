package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos.AnalysisResponse;
import com.deepshield.dto.ApiDtos.ArtifactResponse;
import com.deepshield.dto.ApiDtos.HeatmapResponse;
import com.deepshield.entity.AnalysisResult;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps analysis results to complete analysis response DTOs. */
@Mapper(componentModel = "spring")
public interface AnalysisResultMapper {

    /** Combines an analysis entity and its child DTOs into an API response. */
    @Mapping(target = "videoId", source = "analysis.video.id")
    @Mapping(target = "prediction", expression = "java(analysis.getPrediction().name())")
    AnalysisResponse toResponse(
            AnalysisResult analysis,
            List<ArtifactResponse> artifacts,
            List<HeatmapResponse> heatmaps);
}
