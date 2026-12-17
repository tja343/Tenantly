package com.tenantly.crm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.domain.Tenant;
import com.tenantly.crm.repository.TenantRepository;
import com.tenantly.crm.tenancy.TenantContext;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class OutboxQueueMetricsTest {
    @AfterEach void clearTenant() { TenantContext.clear(); }

    @Test void aggregatesByTierWithoutAddingTenantIdTags() {
        TenantRepository tenants = mock(TenantRepository.class);
        OutboxQueueDepthReader reader = mock(OutboxQueueDepthReader.class);
        SimpleMeterRegistry meters = new SimpleMeterRegistry();
        Tenant first = new Tenant(UUID.randomUUID(), "Pro A", "pro-a", PlanTier.PRO);
        Tenant second = new Tenant(UUID.randomUUID(), "Pro B", "pro-b", PlanTier.PRO);
        when(tenants.findAll()).thenReturn(List.of(first, second));
        when(reader.countPending(first.getId())).thenReturn(3L);
        when(reader.countPending(second.getId())).thenReturn(4L);
        OutboxQueueMetrics metrics = new OutboxQueueMetrics(tenants, reader, meters);

        metrics.refresh();

        var gauge = meters.find("tenantly.outbox.pending").tag("tier", "PRO").gauge();
        assertThat(gauge.value()).isEqualTo(7.0);
        assertThat(gauge.getId().getTags()).containsExactly(
            io.micrometer.core.instrument.Tag.of("tier", "PRO"));
        meters.close();
    }
}
