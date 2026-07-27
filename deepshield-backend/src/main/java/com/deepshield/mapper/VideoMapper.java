package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos.VideoResponse;
import com.deepshield.entity.Video;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps video entities to API response DTOs. */
@Mapper(componentModel = "spring")
public interface VideoMapper {

    /** Converts a video entity to a video response. */
    @Mapping(target = "status", expression = "java(video.getStatus().name())")
    @Mapping(target = "analysisStatus", expression = "java(video.getAnalysisStatus().name())")
    VideoResponse toResponse(Video video);
}
