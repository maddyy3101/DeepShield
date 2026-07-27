package com.deepshield.controller;

import com.deepshield.dto.ApiDtos.DashboardResponse;
import com.deepshield.dto.ApiDtos.VideoResponse;
import com.deepshield.service.DashboardService;
import com.deepshield.service.VideoService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class DashboardController {
    private final DashboardService dashboardService;
    private final VideoService videoService;

    @GetMapping("/dashboard")
    @Cacheable("dashboard")
    public DashboardResponse dashboard() {
        return dashboardService.getDashboard();
    }

    /** Admin view of all videos across all users. */
    @GetMapping("/videos")
    public List<VideoResponse> allVideos() {
        return videoService.list();
    }
}
