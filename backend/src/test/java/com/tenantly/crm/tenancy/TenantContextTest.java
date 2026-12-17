package com.tenantly.crm.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tenantly.crm.domain.PlanTier;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TenantContextTest {

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void bindsAndClearsTenantIdentity() {
        UUID tenantId = UUID.randomUUID();
        TenantContext.set(new TenantContext.TenantIdentity(tenantId, "acme", PlanTier.ENTERPRISE));

        assertThat(TenantContext.requireTenantId()).isEqualTo(tenantId);
        assertThat(TenantContext.requirePlanTier()).isEqualTo(PlanTier.ENTERPRISE);
        assertThat(TenantContext.get()).isPresent();

        TenantContext.clear();

        assertThat(TenantContext.get()).isEmpty();
        assertThatThrownBy(TenantContext::requireTenantId)
            .isInstanceOf(IllegalStateException.class);
    }
}
