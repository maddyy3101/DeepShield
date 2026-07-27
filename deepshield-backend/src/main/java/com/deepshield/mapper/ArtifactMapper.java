package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos.ArtifactResponse;
import com.deepshield.entity.Artifact;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps forensic artifact entities to response DTOs. */
@Mapper(componentModel = "spring")
public interface ArtifactMapper {

    /** Converts an artifact entity to its response representation. */
    @Mapping(target = "type", expression = "java(artifact.getType().name())")
    ArtifactResponse toResponse(Artifact artifact);
}
