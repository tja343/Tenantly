package com.tenantly.crm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.config.TenantCacheProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class TenantCacheServiceTest {
    @Mock StringRedisTemplate redis;
    @Mock ValueOperations<String, String> values;

    @Test void cacheHitDeserializesAndSkipsDatabaseLoader() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.get("tenant-key")).thenReturn("\"cached\"");
        var meters = new SimpleMeterRegistry();
        TenantCacheService cache = new TenantCacheService(redis, new ObjectMapper(),
            new TenantCacheProperties(Duration.ofMinutes(1), Duration.ofMinutes(1)), meters);
        AtomicInteger loads = new AtomicInteger();

        String result = cache.getOrLoad("account-details", "tenant-key", new TypeReference<String>() { },
            Duration.ofMinutes(1), () -> { loads.incrementAndGet(); return "database"; });

        assertThat(result).isEqualTo("cached");
        assertThat(loads).hasValue(0);
        assertThat(meters.counter("tenantly.cache.requests", "cache", "account-details", "result", "hit").count())
            .isEqualTo(1);
        verify(values, never()).set(eq("tenant-key"), any(String.class), any(Duration.class));
        meters.close();
    }

    @Test void cacheMissLoadsAndWritesAndRedisFailureFallsBackToDatabase() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.get("tenant-key")).thenReturn(null).thenThrow(new RedisConnectionFailureException("offline"));
        var meters = new SimpleMeterRegistry();
        TenantCacheService cache = new TenantCacheService(redis, new ObjectMapper(),
            new TenantCacheProperties(Duration.ofMinutes(1), Duration.ofMinutes(1)), meters);

        assertThat(cache.getOrLoad("account-details", "tenant-key", new TypeReference<String>() { },
            Duration.ofMinutes(1), () -> "loaded")).isEqualTo("loaded");
        verify(values).set("tenant-key", "\"loaded\"", Duration.ofMinutes(1));
        assertThat(cache.getOrLoad("account-details", "tenant-key", new TypeReference<String>() { },
            Duration.ofMinutes(1), () -> "fallback")).isEqualTo("fallback");
        assertThat(meters.counter("tenantly.cache.requests", "cache", "account-details", "result", "miss").count())
            .isEqualTo(2);
        meters.close();
    }
}
