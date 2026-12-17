package com.tenantly.crm.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tenantly.crm.config.RateLimitProperties;
import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.tenancy.TenantContext;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

@ExtendWith(MockitoExtension.class)
class TenantRateLimiterTest {
    @Mock StringRedisTemplate redis;

    @AfterEach void cleanup() { }

    @Test void rejectedRequestReturnsRetryAndMetricsOnlyUseTenantTier() {
        UUID tenantId = UUID.randomUUID();
        var identity = new TenantContext.TenantIdentity(tenantId, "acme", PlanTier.FREE);
        var policies = new RateLimitProperties(Map.of(
            PlanTier.FREE, new RateLimitProperties.BucketLimit(60, 1),
            PlanTier.PRO, new RateLimitProperties.BucketLimit(300, 5),
            PlanTier.ENTERPRISE, new RateLimitProperties.BucketLimit(1200, 20)));
        var meters = new SimpleMeterRegistry();
        var limiter = new TenantRateLimiter(redis, policies, meters);
        when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class))).thenReturn(List.of(0L, 1500L));

        TenantRateLimiter.Decision decision = limiter.acquire(identity);

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.retryAfterSeconds()).isEqualTo(2);
        verify(redis).execute(any(RedisScript.class), eq(List.of("tenantly:rate-limit:{" + tenantId + "}")),
            eq("60"), eq("1.0"));
        assertThat(meters.find("tenantly.rate_limit.rejections").tag("tier", "FREE").counter().count()).isEqualTo(1);
        assertThat(meters.find("tenantly.rate_limit.rejections").tag("tenant", tenantId.toString()).counter()).isNull();
        meters.close();
    }
}
