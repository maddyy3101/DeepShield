package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos;
import com.deepshield.entity.Artifact;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-08-12T11:44:46+0530",
    comments = "version: 1.6.2, compiler: Eclipse JDT (IDE) 3.46.100.v20260624-0231, environment: Java 21.0.11 (Eclipse Adoptium)"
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
