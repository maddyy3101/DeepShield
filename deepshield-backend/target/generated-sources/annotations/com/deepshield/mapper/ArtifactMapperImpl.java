package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos;
import com.deepshield.entity.Artifact;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-07-27T23:59:31+0530",
    comments = "version: 1.6.2, compiler: javac, environment: Java 24.0.2 (Homebrew)"
)
@Component
public class ArtifactMapperImpl implements ArtifactMapper {

    @Override
    public ApiDtos.ArtifactResponse toResponse(Artifact artifact) {
        if ( artifact == null ) {
            return null;
        }

        boolean detected = false;
        Double confidence = null;
        String remarks = null;

        detected = artifact.isDetected();
        confidence = artifact.getConfidence();
        remarks = artifact.getRemarks();

        String type = artifact.getType().name();

        ApiDtos.ArtifactResponse artifactResponse = new ApiDtos.ArtifactResponse( type, detected, confidence, remarks );

        return artifactResponse;
    }
}
