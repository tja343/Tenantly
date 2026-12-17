package com.tenantly.crm.security;

import com.tenantly.crm.config.RateLimitProperties;
import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.tenancy.TenantContext;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
public class TenantRateLimiter {
    private static final String LUA = """
        local now_parts = redis.call('TIME')
        local now = tonumber(now_parts[1]) + tonumber(now_parts[2]) / 1000000
        local capacity = tonumber(ARGV[1])
        local refill = tonumber(ARGV[2])
        local values = redis.call('HMGET', KEYS[1], 'tokens', 'updated_at')
        local tokens = tonumber(values[1]) or capacity
        local updated_at = tonumber(values[2]) or now
        tokens = math.min(capacity, tokens + math.max(0, now - updated_at) * refill)
        local allowed = 0
        local retry_ms = 0
        if tokens >= 1 then
            tokens = tokens - 1
            allowed = 1
        else
            retry_ms = math.ceil((1 - tokens) / refill * 1000)
        end
        redis.call('HSET', KEYS[1], 'tokens', tokens, 'updated_at', now)
        redis.call('EXPIRE', KEYS[1], math.max(1, math.ceil(capacity / refill * 2)))
        return { allowed, retry_ms }
        """;
    private static final DefaultRedisScript<List> SCRIPT = new DefaultRedisScript<>(LUA, List.class);

    private final StringRedisTemplate redis;
    private final RateLimitProperties properties;
    private final MeterRegistry meters;

    public TenantRateLimiter(StringRedisTemplate redis, RateLimitProperties properties, MeterRegistry meters) {
        this.redis = redis;
        this.properties = properties;
        this.meters = meters;
    }

    public Decision acquire(TenantContext.TenantIdentity tenant) {
        PlanTier tier = tenant.planTier();
        RateLimitProperties.BucketLimit limit = properties.forPlan(tier);
        String key = "tenantly:rate-limit:{" + tenant.tenantId() + "}";
        try {
            List<?> result = redis.execute(SCRIPT, List.of(key),
                Long.toString(limit.capacity()), Double.toString(limit.refillPerSecond()));
            if (result == null || result.size() != 2) throw new IllegalStateException("Unexpected Redis token-bucket response");
            boolean allowed = asLong(result.get(0)) == 1;
            long retryMillis = asLong(result.get(1));
            if (!allowed) {
                meters.counter("tenantly.rate_limit.rejections", "tier", tier.name()).increment();
            }
            return new Decision(allowed, Math.max(1, (retryMillis + 999) / 1000));
        } catch (DataAccessException ex) {
            // Fail open during Redis outages so a cache/rate-limit dependency cannot take down CRM traffic.
            meters.counter("tenantly.rate_limit.redis_errors", "tier", tier.name()).increment();
            return new Decision(true, 0);
        }
    }

    private long asLong(Object value) {
        if (value instanceof Number number) return number.longValue();
        return Long.parseLong(value.toString());
    }

    public record Decision(boolean allowed, long retryAfterSeconds) { }
}
