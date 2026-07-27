package com.deepshield.controller;

import com.deepshield.dto.ApiDtos.AuditLogResponse;
import com.deepshield.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Provides administrator access to persisted audit events. */
@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {
    private final AuditService auditService;

    /** Returns a paginated audit-log feed. */
    @GetMapping
    public Page<AuditLogResponse> list(Pageable pageable) {
        return auditService.getLogs(pageable);
    }
}
