package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos;
import com.deepshield.entity.Heatmap;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-07-27T23:47:34+0530",
    comments = "version: 1.6.2, compiler: Eclipse JDT (IDE) 3.46.100.v20260624-0231, environment: Java 21.0.11 (Eclipse Adoptium)"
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
