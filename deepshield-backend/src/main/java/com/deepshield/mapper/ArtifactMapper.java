package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos.ArtifactResponse;
import com.deepshield.entity.Artifact;

/** Maps forensic artifact entities to response DTOs. */
public interface ArtifactMapper {

    /** Converts an artifact entity to its response representation. */
    ArtifactResponse toResponse(Artifact artifact);
}
