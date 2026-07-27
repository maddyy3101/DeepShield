package com.deepshield.controller;

import com.deepshield.dto.ApiDtos.AuditLogResponse;
import com.deepshield.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/admin/audit-log")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {
    private final AuditService auditService;

    /** Returns all audit events as a flat list (frontend does not paginate). */
    @GetMapping
    public List<AuditLogResponse> list() {
        return auditService.getAllLogs();
    }
}
