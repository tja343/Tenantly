package com.tenantly.crm.service;

import com.tenantly.crm.repository.TenantOutboxEventRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxQueueDepthReader {
    private final TenantOutboxEventRepository events;

    public OutboxQueueDepthReader(TenantOutboxEventRepository events) { this.events = events; }

    @Transactional(readOnly = true)
    public long countPending(UUID tenantId) { return events.countByTenantIdAndPublishedAtIsNull(tenantId); }
}
