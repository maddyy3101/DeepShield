package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos;
import com.deepshield.entity.Heatmap;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-07-28T01:08:50+0530",
    comments = "version: 1.6.2, compiler: javac, environment: Java 24.0.2 (Homebrew)"
)
@Component
public class HeatmapMapperImpl implements HeatmapMapper {

    @Override
    public ApiDtos.HeatmapResponse toResponse(Heatmap heatmap) {
        if ( heatmap == null ) {
            return null;
        }

        int frameNumber = 0;
        String imagePath = null;
        String description = null;

        frameNumber = heatmap.getFrameNumber();
        imagePath = heatmap.getImagePath();
        description = heatmap.getDescription();

        ApiDtos.HeatmapResponse heatmapResponse = new ApiDtos.HeatmapResponse( frameNumber, imagePath, description );

        return heatmapResponse;
    }
}
