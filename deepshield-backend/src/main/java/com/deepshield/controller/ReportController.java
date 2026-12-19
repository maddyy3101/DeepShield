package com.deepshield.controller;

import com.deepshield.report.PdfReportService;
import lombok.*;
import org.springframework.core.io.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.nio.file.*;
import java.util.*;
import jakarta.servlet.http.HttpServletRequest;
import com.deepshield.entity.User;
import com.deepshield.service.AuditService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {
    private final PdfReportService reports;
    private final AuditService auditService;

    @GetMapping("/{analysisId}/pdf")
    public ResponseEntity<Resource> download(@PathVariable UUID analysisId, @AuthenticationPrincipal User user,
            HttpServletRequest request) throws Exception {
        Path p = reports.generate(analysisId, user);
        auditService.log(user, "DOWNLOAD_REPORT", "ANALYSIS", analysisId, request.getRemoteAddr(),
                request.getHeader("User-Agent"));
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + p.getFileName())
                .contentType(MediaType.APPLICATION_PDF).body(new FileSystemResource(p));
    }
}
