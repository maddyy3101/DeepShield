package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos.HeatmapResponse;
import com.deepshield.entity.Heatmap;
import org.mapstruct.Mapper;

/** Maps heatmap entities to response DTOs. */
@Mapper(componentModel = "spring")
public interface HeatmapMapper {

    /** Converts a heatmap entity to its response representation. */
    HeatmapResponse toResponse(Heatmap heatmap);
}
