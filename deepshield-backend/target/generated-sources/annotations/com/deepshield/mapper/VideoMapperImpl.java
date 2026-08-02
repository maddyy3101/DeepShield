package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos;
import com.deepshield.entity.Video;
import java.time.Instant;
import java.util.UUID;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-08-02T17:04:34+0530",
    comments = "version: 1.6.2, compiler: Eclipse JDT (IDE) 3.46.100.v20260624-0231, environment: Java 21.0.11 (Eclipse Adoptium)"
)
@Component
public class VideoMapperImpl implements VideoMapper {

    @Override
    public ApiDtos.VideoResponse toResponse(Video video) {
        if ( video == null ) {
            return null;
        }

        UUID id = null;
        String videoName = null;
        String originalFileName = null;
        long fileSize = 0L;
        String fileHash = null;
        Instant uploadTime = null;

        id = video.getId();
        videoName = video.getVideoName();
        originalFileName = video.getOriginalFileName();
        fileSize = video.getFileSize();
        fileHash = video.getFileHash();
        uploadTime = video.getUploadTime();

        String status = video.getStatus().name();
        String analysisStatus = video.getAnalysisStatus().name();

        ApiDtos.VideoResponse videoResponse = new ApiDtos.VideoResponse( id, videoName, originalFileName, fileSize, fileHash, status, analysisStatus, uploadTime );

        return videoResponse;
    }
}
