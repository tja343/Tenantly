package com.tenantly.crm.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.config.MessagingProperties;
import com.tenantly.crm.domain.Tenant;
import com.tenantly.crm.domain.TenantOutboxEvent;
import com.tenantly.crm.messaging.TenantEventMessage;
import com.tenantly.crm.repository.TenantRepository;
import com.tenantly.crm.repository.TenantOutboxEventRepository;
import com.tenantly.crm.tenancy.TenantContext;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Component
public class TenantOutboxPublisher {
    private static final Logger log = LoggerFactory.getLogger(TenantOutboxPublisher.class);
    private final TenantRepository tenants;
    private final TenantOutboxBatchPublisher batchPublisher;
    private final boolean enabled;

    public TenantOutboxPublisher(TenantRepository tenants, TenantOutboxBatchPublisher batchPublisher,
        MessagingProperties properties) {
        this.tenants = tenants; this.batchPublisher = batchPublisher; this.enabled = properties.outboxEnabled();
    }

    @Scheduled(fixedDelayString = "${tenantly.messaging.outbox-poll-interval:1s}")
    public void publish() {
        if (!enabled) return;
        MDC.put("trace_id", java.util.UUID.randomUUID().toString());
        try {
            for (Tenant tenant : tenants.findAll()) {
                TenantContext.set(new TenantContext.TenantIdentity(tenant.getId(), tenant.getSlug(), tenant.getPlanTier()));
                MDC.put("tenant_id", tenant.getId().toString());
                try {
                    batchPublisher.publishTenantBatch();
                } catch (Exception ex) {
                    log.warn("Outbox polling failed for tenantId={}", tenant.getId(), ex);
                } finally {
                    TenantContext.clear();
                    MDC.remove("tenant_id");
                }
            }
        } finally {
            TenantContext.clear();
            MDC.remove("tenant_id");
            MDC.remove("trace_id");
        }
    }
}

@Service
class TenantOutboxBatchPublisher {
    private static final Logger log = LoggerFactory.getLogger(TenantOutboxBatchPublisher.class);
    private final TenantOutboxEventRepository events;
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper objectMapper;
    private final MessagingProperties properties;

    TenantOutboxBatchPublisher(TenantOutboxEventRepository events, KafkaTemplate<String, String> kafka,
        ObjectMapper objectMapper, MessagingProperties properties) {
        this.events = events; this.kafka = kafka; this.objectMapper = objectMapper; this.properties = properties;
    }

    @Transactional
    public void publishTenantBatch() {
        var identity = TenantContext.get().orElseThrow();
        List<TenantOutboxEvent> pending = events.findByTenantIdAndPublishedAtIsNullOrderByCreatedAtAsc(
            identity.tenantId(), PageRequest.of(0, properties.maxOutboxBatchSize()));
        for (TenantOutboxEvent event : pending) {
            try {
                JsonNode payload = objectMapper.readTree(event.getPayload());
                String message = objectMapper.writeValueAsString(new TenantEventMessage(event.getId(), event.getTenantId(),
                    event.getCreatedBy(), event.getEventType(), payload));
                var result = kafka.send(properties.topic(), event.getTenantId().toString(), message)
                    .get(5, TimeUnit.SECONDS);
                RecordMetadata metadata = result.getRecordMetadata();
                log.debug("Published tenant event tenantId={} eventId={} topic={} partition={} offset={}",
                    event.getTenantId(), event.getId(), metadata.topic(), metadata.partition(), metadata.offset());
                event.markPublished(Instant.now());
            } catch (Exception ex) {
                event.recordFailure(ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage());
                log.warn("Could not publish tenant event tenantId={} eventId={} attempt={}",
                    event.getTenantId(), event.getId(), event.getAttempts(), ex);
                break;
            }
        }
    }
}
