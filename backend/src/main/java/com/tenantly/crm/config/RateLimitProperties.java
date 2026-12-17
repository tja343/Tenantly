package com.tenantly.crm.config;

import com.tenantly.crm.domain.PlanTier;
import java.util.EnumSet;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tenantly.rate-limit")
public record RateLimitProperties(Map<PlanTier, BucketLimit> plans) {
    public RateLimitProperties {
        if (plans == null || !plans.keySet().containsAll(EnumSet.allOf(PlanTier.class))) {
            throw new IllegalArgumentException("Rate-limit policies must be configured for every plan tier");
        }
    }

    public record BucketLimit(long capacity, double refillPerSecond) {
        public BucketLimit {
            if (capacity < 1 || refillPerSecond <= 0 || !Double.isFinite(refillPerSecond)) {
                throw new IllegalArgumentException("Rate-limit capacity and refill rate must be positive");
            }
        }
    }

    public BucketLimit forPlan(PlanTier planTier) {
        BucketLimit limit = plans == null ? null : plans.get(planTier);
        if (limit == null) throw new IllegalStateException("No rate-limit policy configured for " + planTier);
        return limit;
    }
}
