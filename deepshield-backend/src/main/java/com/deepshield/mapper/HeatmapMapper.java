package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos.HeatmapResponse;
import com.deepshield.entity.Heatmap;

/** Maps heatmap entities to response DTOs. */
public interface HeatmapMapper {

    /** Converts a heatmap entity to its response representation. */
    HeatmapResponse toResponse(Heatmap heatmap);
}
