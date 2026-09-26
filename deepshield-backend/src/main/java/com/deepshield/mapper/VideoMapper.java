package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos.VideoResponse;
import com.deepshield.entity.Video;

/** Maps video entities to API response DTOs. */
public interface VideoMapper {

    /** Converts a video entity to a video response. */
    VideoResponse toResponse(Video video);
}
