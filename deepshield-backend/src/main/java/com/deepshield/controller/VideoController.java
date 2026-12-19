package com.deepshield.controller;

import com.deepshield.client.InferenceDtos.Progress;
import com.deepshield.dto.ApiDtos.*;
import com.deepshield.entity.User;
import com.deepshield.service.*;
import lombok.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/videos")
@RequiredArgsConstructor
public class VideoController {
    private final VideoService videos;
    private final AnalysisService analysis;

    @PostMapping("/upload")
    @PreAuthorize("hasAnyRole('ADMIN','INVESTIGATOR','ANALYST')")
    public VideoResponse upload(@RequestParam("file") MultipartFile f, @AuthenticationPrincipal User u,
            HttpServletRequest request) {
        return videos.upload(f, u, request.getRemoteAddr(), request.getHeader("User-Agent"));
    }

    @GetMapping
    public List<VideoResponse> list(@AuthenticationPrincipal User u) {
        return videos.listForUser(u);
    }

    @GetMapping("/{id}")
    public VideoResponse get(@PathVariable UUID id, @AuthenticationPrincipal User user) {
        return videos.getResponse(id, user);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','INVESTIGATOR')")
    public void delete(@PathVariable UUID id, @AuthenticationPrincipal User user, HttpServletRequest request) {
        videos.delete(id, user, request.getRemoteAddr(), request.getHeader("User-Agent"));
    }

    @PostMapping("/{id}/analyze")
    @PreAuthorize("hasAnyRole('ADMIN','INVESTIGATOR','ANALYST')")
    public AnalysisResponse analyze(@PathVariable UUID id, @AuthenticationPrincipal User user, HttpServletRequest request,
            @RequestHeader(value = "X-Inference-Request-Id", required = false) String requestId) {
        return analysis.analyze(id, user, request.getRemoteAddr(), request.getHeader("User-Agent"), requestId == null ? UUID.randomUUID().toString() : requestId);
    }

    @GetMapping("/{id}/progress")
    public Progress progress(@PathVariable UUID id, @AuthenticationPrincipal User user, @RequestParam String requestId) {
        return analysis.progress(id, user, requestId);
    }

    @PostMapping("/{id}/analysis/photo-metrics")
    @PreAuthorize("hasAnyRole('ADMIN','INVESTIGATOR','ANALYST')")
    public List<ArtifactResponse> calculatePhotoMetrics(@PathVariable UUID id, @AuthenticationPrincipal User user) {
        return analysis.calculatePhotoMetrics(id, user);
    }

    /** Frontend calls GET /api/videos/{videoId}/analysis to fetch the analysis for a video. */
    @GetMapping("/{id}/analysis")
    public AnalysisResponse getAnalysis(@PathVariable UUID id, @AuthenticationPrincipal User user) {
        return analysis.getByVideoId(id, user);
    }
}
