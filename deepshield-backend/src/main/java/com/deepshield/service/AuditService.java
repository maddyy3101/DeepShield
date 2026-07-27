package com.deepshield.service;

import com.deepshield.dto.ApiDtos.AuditLogResponse;
import com.deepshield.entity.AuditLog;
import com.deepshield.entity.User;
import com.deepshield.repository.AuditLogRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/** Persists and retrieves forensic activity audit events. */
@Service
@RequiredArgsConstructor
public class AuditService {
    private final AuditLogRepository auditLogRepository;

    /** Records an action attributed to a user and HTTP client. */
    public void log(User user, String action, String ipAddress, String userAgent) {
        log(user, action, null, null, ipAddress, userAgent);
    }

    /** Records an action with optional resource context. */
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

    /** Returns an administrator-visible page of audit events. */
    public Page<AuditLogResponse> getLogs(Pageable pageable) {
        return auditLogRepository.findAll(pageable).map(log -> new AuditLogResponse(
                log.getId(),
                log.getUser() == null ? null : log.getUser().getId(),
                log.getAction(),
                log.getResourceType(),
                log.getResourceId(),
                log.getIpAddress(),
                log.getBrowser(),
                log.getCreatedAt()));
    }
}
