package com.deepshield.controller;

import com.deepshield.dto.ApiDtos.DashboardResponse;
import com.deepshield.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Exposes aggregate investigation dashboard statistics. */
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {
    private final DashboardService dashboardService;

    /** Returns the current dashboard metrics. */
    @GetMapping
    @Cacheable("dashboard")
    public DashboardResponse dashboard() {
        return dashboardService.getDashboard();
    }
}
