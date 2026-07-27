package com.deepshield.service;

import com.deepshield.dto.ApiDtos.AuditLogResponse;
import com.deepshield.entity.AuditLog;
import com.deepshield.entity.User;
import com.deepshield.repository.AuditLogRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuditService {
    private final AuditLogRepository auditLogRepository;

    public void log(User user, String action, String ipAddress, String userAgent) {
        log(user, action, null, null, ipAddress, userAgent);
    }

    public void log(User user, String action, String resourceType, UUID resourceId, String ipAddress, String userAgent) {
        AuditLog auditLog = new AuditLog();
        auditLog.setUser(user);
        auditLog.setAction(action);
        auditLog.setResourceType(resourceType);
        auditLog.setResourceId(resourceId == null ? null : resourceId.toString());
        auditLog.setIpAddress(ipAddress);
        auditLog.setBrowser(userAgent);
        auditLogRepository.save(auditLog);
    }

    /** Returns all audit events mapped to the frontend-expected field names. */
    public List<AuditLogResponse> getAllLogs() {
        return auditLogRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    /** Paginated variant kept for internal use. */
    public Page<AuditLogResponse> getLogs(Pageable pageable) {
        return auditLogRepository.findAll(pageable).map(this::toResponse);
    }

    private AuditLogResponse toResponse(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getCreatedAt(),
                log.getUser() == null ? null : log.getUser().getId(),
                log.getUser() == null ? "System" : log.getUser().getName(),
                log.getAction(),
                log.getIpAddress(),
                log.getBrowser());
    }
}
