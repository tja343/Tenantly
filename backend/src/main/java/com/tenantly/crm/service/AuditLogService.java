package com.tenantly.crm.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.domain.AuditLog;
import com.tenantly.crm.domain.CrmEntityType;
import com.tenantly.crm.repository.AuditLogRepository;
import com.tenantly.crm.security.SecurityUtils;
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
    private final ObjectMapper objectMapper;

    public AuditLogService(AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void record(CrmEntityType entityType, UUID entityId, String action, Map<String, Object> details) {
        UUID tenantId = TenantContext.requireTenantId();
        UUID actorId = SecurityUtils.currentUserId();
        String jsonDetails = serialize(details);
        auditLogRepository.save(new AuditLog(
            UUID.randomUUID(),
            tenantId,
            actorId,
            entityType,
            entityId,
            action,
            jsonDetails
        ));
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

    private String serialize(Map<String, Object> details) {
        if (details == null || details.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }
}
