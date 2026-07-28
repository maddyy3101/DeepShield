package com.deepshield.service;

import com.deepshield.dto.ApiDtos.*;
import com.deepshield.entity.*;
import com.deepshield.exception.Exceptions.*;
import com.deepshield.mapper.VideoMapper;
import com.deepshield.repository.*;
import lombok.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

@Service
@RequiredArgsConstructor
public class VideoService {
    private final VideoRepository videos;
    private final StorageService storage;
    private final VideoMapper videoMapper;
    private final AuditService auditService;
    private static final Set<String> TYPES = Set.of("mp4", "avi", "mov", "mkv");

    @Transactional
    public VideoResponse upload(MultipartFile f, User u, String ipAddress, String userAgent) {
        if (f == null || f.isEmpty())
            throw new IllegalArgumentException("Video file is required");
        String ext = extension(f.getOriginalFilename());
        if (!TYPES.contains(ext))
            throw new IllegalArgumentException("Only mp4, avi, mov, and mkv are supported");
        String hash = storage.hash(f);
        if (videos.existsByFileHash(hash))
            throw new DuplicateVideoException();
        var v = new Video();
        v.setVideoName(f.getOriginalFilename());
        v.setOriginalFileName(f.getOriginalFilename());
        v.setFileHash(hash);
        v.setFileSize(f.getSize());
        v.setFilePath(storage.storeVideo(f, hash));
        v.setUploadedBy(u);
        Video saved = videos.save(v);
        auditService.log(u, "UPLOAD", "VIDEO", saved.getId(), ipAddress, userAgent);
        return videoMapper.toResponse(saved);
    }

    public List<VideoResponse> list() {
        return videos.findAll(PageRequest.of(0, 100, Sort.by("uploadTime").descending())).stream()
                .map(videoMapper::toResponse)
                .toList();
    }

    public List<VideoResponse> listForUser(User user) {
        return videos.findByUploadedByOrderByUploadTimeDesc(user).stream()
                .map(videoMapper::toResponse)
                .toList();
    }

    public Video get(UUID id) {
        return videos.findById(id).orElseThrow(VideoNotFoundException::new);
    }

    public VideoResponse getResponse(UUID id) {
        return videoMapper.toResponse(get(id));
    }

    @Transactional
    public void delete(UUID id, User user, String ipAddress, String userAgent) {
        var v = get(id);
        storage.delete(v.getFilePath());
        v.setStatus(Video.Status.DELETED);
        videos.save(v);
        auditService.log(user, "DELETE", "VIDEO", id, ipAddress, userAgent);
    }

    private String extension(String n) {
        int i = n == null ? -1 : n.lastIndexOf('.');
        return i < 0 ? "" : n.substring(i + 1).toLowerCase();
    }
}
