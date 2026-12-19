package com.deepshield.controller;

import com.deepshield.entity.User;
import com.deepshield.service.AnalysisService;
import com.deepshield.service.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/analysis")
@RequiredArgsConstructor
public class HeatmapController {
    private final AnalysisService analysis;
    private final StorageService storage;

    @GetMapping("/{analysisId}/heatmaps/{index}")
    public ResponseEntity<Resource> image(@PathVariable UUID analysisId, @PathVariable int index,
            @RequestParam(defaultValue = "false") boolean original, @AuthenticationPrincipal User user) {
        String storedPath = analysis.getHeatmapPath(analysisId, index, user);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noStore())
                .body(new FileSystemResource(storage.heatmap(storedPath, original)));
    }
}
