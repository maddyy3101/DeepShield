package com.deepshield.repository;

import com.deepshield.entity.AuditLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    List<AuditLog> findByResourceIdInAndActionInOrderByCreatedAtAscIdAsc(
            Collection<String> resourceIds, Collection<String> actions, Pageable limit);
}
