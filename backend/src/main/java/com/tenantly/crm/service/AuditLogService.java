package com.tenantly.crm.service;

import com.tenantly.crm.domain.CrmEntityType;
import com.tenantly.crm.repository.AuditLogRepository;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.AuditLogResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final TenantOutboxService outbox;

    public AuditLogService(AuditLogRepository auditLogRepository, TenantOutboxService outbox) {
        this.auditLogRepository = auditLogRepository;
        this.outbox = outbox;
    }

    @Transactional
    public void record(CrmEntityType entityType, UUID entityId, String action, Map<String, Object> details) {
        outbox.enqueue("AUDIT_LOG_CREATED", Map.of(
            "entityType", entityType.name(),
            "entityId", entityId.toString(),
            "action", action,
            "details", details == null ? Map.of() : details
        ));
    }

    @Transactional
    public void enqueueEmailNotification(String to, String subject, String body) {
        outbox.enqueue("EMAIL_NOTIFICATION_REQUESTED", Map.of("to", to, "subject", subject, "body", body));
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public List<AuditLogResponse> listRecent() {
        UUID tenantId = TenantContext.requireTenantId();
        return auditLogRepository.findTop100ByTenantIdOrderByCreatedAtDesc(tenantId)
            .stream()
            .map(AuditLogResponse::from)
            .toList();
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public List<AuditLogResponse> listForEntity(CrmEntityType entityType, UUID entityId) {
        UUID tenantId = TenantContext.requireTenantId();
        return auditLogRepository.findAllByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(
                tenantId, entityType, entityId)
            .stream()
            .map(AuditLogResponse::from)
            .toList();
    }

}
