package com.tenantly.crm.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.domain.TenantOutboxEvent;
import com.tenantly.crm.repository.TenantOutboxEventRepository;
import com.tenantly.crm.security.SecurityUtils;
import com.tenantly.crm.tenancy.TenantContext;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantOutboxService {
    private final TenantOutboxEventRepository events;
    private final ObjectMapper objectMapper;

    public TenantOutboxService(TenantOutboxEventRepository events, ObjectMapper objectMapper) {
        this.events = events;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public UUID enqueue(String eventType, Map<String, Object> payload) {
        UUID tenantId = TenantContext.requireTenantId();
        UUID actorId = SecurityUtils.currentUserId();
        try {
            UUID id = UUID.randomUUID();
            events.save(new TenantOutboxEvent(id, tenantId, actorId, actorId, eventType,
                objectMapper.writeValueAsString(payload == null ? Map.of() : payload)));
            return id;
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Could not serialize event payload", ex);
        }
    }
}
