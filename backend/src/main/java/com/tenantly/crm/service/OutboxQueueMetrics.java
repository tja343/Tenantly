package com.tenantly.crm.service;

import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.domain.Tenant;
import com.tenantly.crm.repository.TenantRepository;
import com.tenantly.crm.tenancy.TenantContext;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Aggregates per-tenant outbox depth into plan-tier gauges to avoid tenant-id metric cardinality. */
@Component
@ConditionalOnProperty(prefix = "tenantly.messaging", name = "outbox-metrics-enabled", havingValue = "true", matchIfMissing = true)
public class OutboxQueueMetrics {
    private static final Logger log = LoggerFactory.getLogger(OutboxQueueMetrics.class);
    private final TenantRepository tenants;
    private final OutboxQueueDepthReader queueDepthReader;
    private final Map<PlanTier, AtomicLong> depthByTier = new EnumMap<>(PlanTier.class);

    public OutboxQueueMetrics(TenantRepository tenants, OutboxQueueDepthReader queueDepthReader, MeterRegistry meters) {
        this.tenants = tenants; this.queueDepthReader = queueDepthReader;
        for (PlanTier tier : PlanTier.values()) {
            AtomicLong depth = new AtomicLong();
            depthByTier.put(tier, depth);
            Gauge.builder("tenantly.outbox.pending", depth, AtomicLong::doubleValue)
                .description("Unpublished outbox events, aggregated by tenant plan tier")
                .tag("tier", tier.name())
                .register(meters);
        }
    }

    @Scheduled(fixedDelayString = "${tenantly.messaging.outbox-metrics-refresh-interval:15s}")
    public void refresh() {
        MDC.put("trace_id", java.util.UUID.randomUUID().toString());
        try {
            EnumMap<PlanTier, Long> totals = new EnumMap<>(PlanTier.class);
            for (PlanTier tier : PlanTier.values()) totals.put(tier, 0L);
            for (Tenant tenant : tenants.findAll()) {
                TenantContext.set(new TenantContext.TenantIdentity(tenant.getId(), tenant.getSlug(), tenant.getPlanTier()));
                MDC.put("tenant_id", tenant.getId().toString());
                try {
                    long pending = queueDepthReader.countPending(tenant.getId());
                    totals.compute(tenant.getPlanTier(), (tier, current) -> current + pending);
                } catch (Exception ex) {
                    log.warn("Could not read outbox depth for tenantId={}", tenant.getId(), ex);
                } finally {
                    TenantContext.clear();
                    MDC.remove("tenant_id");
                }
            }
            totals.forEach((tier, total) -> depthByTier.get(tier).set(total));
        } finally {
            TenantContext.clear();
            MDC.remove("tenant_id");
            MDC.remove("trace_id");
        }
    }
}
