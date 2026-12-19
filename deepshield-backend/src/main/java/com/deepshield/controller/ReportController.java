package com.deepshield.controller;

import com.deepshield.entity.User;
import com.deepshield.report.ReportService;
import com.deepshield.service.AuditService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuuMMdd").withZone(ZoneOffset.UTC);
    private final ReportService reports;
    private final AuditService auditService;

    @GetMapping("/{analysisId}/pdf")
    public ResponseEntity<byte[]> download(@PathVariable UUID analysisId, @AuthenticationPrincipal User user,
            HttpServletRequest request) {
        var report = reports.getOrCreate(analysisId, user);
        auditService.log(user, "DOWNLOAD_REPORT", "ANALYSIS", analysisId, request.getRemoteAddr(),
                request.getHeader("User-Agent"));
        String filename = "DeepShield-Report-" + analysisId.toString().substring(0, 8) + "-"
                + DATE.format(report.generatedAt()) + ".pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("X-Report-SHA256", report.sha256())
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(report.bytes().length)
                .body(report.bytes());
    }
}
