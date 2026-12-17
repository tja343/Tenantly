package com.tenantly.crm.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.config.RateLimitProperties;
import com.tenantly.crm.config.TenantCacheProperties;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.security.TenantRateLimiter;
import com.tenantly.crm.tenancy.TenantContext;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RedisInfrastructureIntegrationTest {
    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    private LettuceConnectionFactory connectionFactory;
    private StringRedisTemplate redis;
    private SimpleMeterRegistry meters;
    private UUID tenantA;
    private UUID tenantB;

    @BeforeAll void connect() {
        connectionFactory = new LettuceConnectionFactory(REDIS.getHost(), REDIS.getMappedPort(6379));
        connectionFactory.afterPropertiesSet();
        redis = new StringRedisTemplate(connectionFactory);
        redis.afterPropertiesSet();
        meters = new SimpleMeterRegistry();
        tenantA = UUID.randomUUID(); tenantB = UUID.randomUUID();
    }

    @AfterAll void close() {
        if (connectionFactory != null) connectionFactory.destroy();
        if (meters != null) meters.close();
    }

    @Test void tenantPrefixedCacheSeparatesValuesAndInvalidatesWrites() {
        TenantCacheService cache = new TenantCacheService(redis, new ObjectMapper(),
            new TenantCacheProperties(Duration.ofMinutes(5), Duration.ofMinutes(15)), meters);
        UUID accountId = UUID.randomUUID();
        String keyA = cache.accountKey(tenantA, accountId);
        String keyB = cache.accountKey(tenantB, accountId);
        TypeReference<String> type = new TypeReference<>() { };

        assertThat(cache.getOrLoad("account-details", keyA, type, Duration.ofMinutes(5), () -> "Tenant A"))
            .isEqualTo("Tenant A");
        assertThat(cache.getOrLoad("account-details", keyB, type, Duration.ofMinutes(5), () -> "Tenant B"))
            .isEqualTo("Tenant B");
        assertThat(cache.getOrLoad("account-details", keyA, type, Duration.ofMinutes(5), () -> "stale loader"))
            .isEqualTo("Tenant A");

        cache.evictAccount(tenantA, accountId);
        assertThat(cache.getOrLoad("account-details", keyA, type, Duration.ofMinutes(5), () -> "Updated A"))
            .isEqualTo("Updated A");
        assertThat(meters.counter("tenantly.cache.requests", "cache", "account-details", "result", "hit").count())
            .isEqualTo(1);
    }

    @Test void tokenBucketIsAtomicPerTenantAndReportsRetryDelay() {
        RateLimitProperties limits = new RateLimitProperties(Map.of(
            PlanTier.FREE, new RateLimitProperties.BucketLimit(2, 0.1),
            PlanTier.PRO, new RateLimitProperties.BucketLimit(5, 1),
            PlanTier.ENTERPRISE, new RateLimitProperties.BucketLimit(10, 2)));
        TenantRateLimiter limiter = new TenantRateLimiter(redis, limits, meters);
        var freeTenant = new TenantContext.TenantIdentity(tenantA, "free", PlanTier.FREE);
        var otherTenant = new TenantContext.TenantIdentity(tenantB, "other", PlanTier.FREE);

        assertThat(limiter.acquire(freeTenant).allowed()).isTrue();
        assertThat(limiter.acquire(freeTenant).allowed()).isTrue();
        TenantRateLimiter.Decision rejected = limiter.acquire(freeTenant);
        assertThat(rejected.allowed()).isFalse();
        assertThat(rejected.retryAfterSeconds()).isPositive();
        assertThat(limiter.acquire(otherTenant).allowed()).isTrue();
        assertThat(meters.counter("tenantly.rate_limit.rejections", "tier", "FREE").count()).isEqualTo(1);
    }
}
