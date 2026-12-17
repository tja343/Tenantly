package com.tenantly.crm.repository;

import com.tenantly.crm.domain.AuditLog;
import com.tenantly.crm.domain.CrmEntityType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    List<AuditLog> findTop100ByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    List<AuditLog> findAllByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(
        UUID tenantId,
        CrmEntityType entityType,
        UUID entityId
    );
}
