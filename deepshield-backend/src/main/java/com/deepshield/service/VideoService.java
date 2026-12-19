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
import java.io.IOException;
import java.util.*;

@Service
@RequiredArgsConstructor
public class VideoService {
    private final VideoRepository videos;
    private final StorageService storage;
    private final VideoMapper videoMapper;
    private final AuditService auditService;
    private static final Set<String> TYPES = Set.of("mp4", "avi", "mov", "mkv");

    private static final Set<String> IMAGE_TYPES = Set.of("jpg", "jpeg", "png");
    private static final long MAX_IMAGE_BYTES = 50L * 1024 * 1024;
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xff, (byte) 0xd8, (byte) 0xff};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};

    @Transactional
    public VideoResponse upload(MultipartFile f, User u, String ipAddress, String userAgent) {
        if (f == null || f.isEmpty())
            throw new IllegalArgumentException("A video or photo file is required");
        String ext = extension(f.getOriginalFilename());
        boolean isImage = IMAGE_TYPES.contains(ext);
        if (isImage) {
            validateImage(f, ext);
        } else if (!TYPES.contains(ext)) {
            throw new IllegalArgumentException("Only mp4, avi, mov, mkv, jpg, jpeg, and png are supported");
        }
        String hash = storage.hash(f);
        if (videos.existsByFileHash(hash))
            throw new DuplicateVideoException();
        var v = new Video();
        v.setMediaType(isImage ? Video.MediaType.IMAGE : Video.MediaType.VIDEO);
        v.setVideoName(f.getOriginalFilename());
        v.setOriginalFileName(f.getOriginalFilename());
        v.setFileHash(hash);
        v.setFileSize(f.getSize());
        v.setFilePath(storage.storeVideo(f, hash));
        v.setUploadedBy(u);
        Video saved = videos.save(v);
        auditService.log(u, "UPLOAD", saved.getMediaType().name(), saved.getId(), ipAddress, userAgent);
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

    @Transactional(readOnly = true)
    public Video getOwned(UUID id, User user) {
        var video = videos.findById(id).orElseThrow(VideoNotFoundException::new);
        if (user == null || video.getStatus() == Video.Status.DELETED) {
            throw new VideoNotFoundException();
        }
        boolean admin = user.getRole() != null && user.getRole().getName() == Role.RoleName.ADMIN;
        if (!admin && !video.getUploadedBy().getId().equals(user.getId())) {
            throw new VideoNotFoundException();
        }
        return video;
    }

    @Transactional(readOnly = true)
    public VideoResponse getResponse(UUID id, User user) {
        return videoMapper.toResponse(getOwned(id, user));
    }

    @Transactional
    public void delete(UUID id, User user, String ipAddress, String userAgent) {
        var v = getOwned(id, user);
        storage.delete(v.getFilePath());
        v.setStatus(Video.Status.DELETED);
        videos.save(v);
        auditService.log(user, "DELETE", "VIDEO", id, ipAddress, userAgent);
    }

    private void validateImage(MultipartFile file, String extension) {
        if (file.getSize() > MAX_IMAGE_BYTES)
            throw new IllegalArgumentException("Image exceeds 50 MB");
        byte[] expected = extension.equals("png") ? PNG_SIGNATURE : JPEG_SIGNATURE;
        try (var stream = file.getInputStream()) {
            if (!Arrays.equals(stream.readNBytes(expected.length), expected))
                throw new IllegalArgumentException("File contents do not match the JPG or PNG extension");
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read the image", e);
        }
    }

    private String extension(String n) {
        int i = n == null ? -1 : n.lastIndexOf('.');
        return i < 0 ? "" : n.substring(i + 1).toLowerCase();
    }
}
