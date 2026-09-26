package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos.AnalysisResponse;
import com.deepshield.dto.ApiDtos.ArtifactResponse;
import com.deepshield.dto.ApiDtos.HeatmapResponse;
import com.deepshield.entity.AnalysisResult;
import java.util.List;

/** Maps analysis results to complete analysis response DTOs. */
public interface AnalysisResultMapper {

    /** Combines an analysis entity and its child DTOs into an API response. */
    AnalysisResponse toResponse(
            AnalysisResult analysis,
            List<ArtifactResponse> artifacts,
            List<HeatmapResponse> heatmaps);
}
