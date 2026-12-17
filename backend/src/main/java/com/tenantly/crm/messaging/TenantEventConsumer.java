package com.tenantly.crm.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.domain.Tenant;
import com.tenantly.crm.repository.TenantRepository;
import com.tenantly.crm.service.TenantEventProcessor;
import com.tenantly.crm.tenancy.TenantContext;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class TenantEventConsumer {
    private static final Logger log = LoggerFactory.getLogger(TenantEventConsumer.class);
    private final ObjectMapper objectMapper;
    private final TenantRepository tenants;
    private final TenantEventProcessor processor;
    private final MeterRegistry meters;

    public TenantEventConsumer(ObjectMapper objectMapper, TenantRepository tenants,
        TenantEventProcessor processor, MeterRegistry meters) {
        this.objectMapper = objectMapper; this.tenants = tenants; this.processor = processor; this.meters = meters;
    }

    @KafkaListener(topics = "${tenantly.messaging.topic}")
    public void consume(String raw) throws Exception {
        TenantEventMessage event = objectMapper.readValue(raw, TenantEventMessage.class);
        Tenant tenant = tenants.findById(event.tenantId())
            .orElseThrow(() -> new IllegalStateException("Event references an unknown tenant"));
        TenantContext.set(new TenantContext.TenantIdentity(tenant.getId(), tenant.getSlug(), tenant.getPlanTier()));
        bindEventLogContext(event);
        try {
            processor.process(event);
            meters.counter("tenantly.messaging.events", "type", event.type(), "result", "processed").increment();
        } catch (RuntimeException ex) {
            meters.counter("tenantly.messaging.events", "type", event.type(), "result", "failed").increment();
            throw ex;
        } finally {
            TenantContext.clear();
            clearEventLogContext();
        }
    }

    @KafkaListener(topics = "${tenantly.messaging.dead-letter-topic}", groupId = "tenantly-crm-dlt")
    public void consumeDeadLetter(String raw) throws Exception {
        TenantEventMessage event = objectMapper.readValue(raw, TenantEventMessage.class);
        Tenant tenant = tenants.findById(event.tenantId())
            .orElseThrow(() -> new IllegalStateException("Dead-letter event references an unknown tenant"));
        TenantContext.set(new TenantContext.TenantIdentity(tenant.getId(), tenant.getSlug(), tenant.getPlanTier()));
        bindEventLogContext(event);
        try {
            processor.markDeadLetteredImport(event);
            log.error("Tenant event is in dead-letter queue tenantId={} eventId={} type={}",
                tenant.getId(), event.eventId(), event.type());
            meters.counter("tenantly.messaging.events", "type", event.type(), "result", "dead_lettered").increment();
        } finally {
            TenantContext.clear();
            clearEventLogContext();
        }
    }

    private void bindEventLogContext(TenantEventMessage event) {
        MDC.put("trace_id", event.eventId().toString());
        MDC.put("tenant_id", event.tenantId().toString());
        MDC.put("user_id", event.actorId().toString());
    }

    private void clearEventLogContext() {
        MDC.remove("trace_id");
        MDC.remove("tenant_id");
        MDC.remove("user_id");
    }
}
