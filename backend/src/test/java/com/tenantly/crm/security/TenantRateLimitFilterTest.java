package com.tenantly.crm.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.tenancy.TenantContext;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;

@ExtendWith(MockitoExtension.class)
class TenantRateLimitFilterTest {
    @Mock TenantRateLimiter limiter;

    @AfterEach void cleanUp() { TenantContext.clear(); }

    @Test void rejectedTenantRequestGets429AndRetryAfter() throws Exception {
        UUID tenantId = UUID.randomUUID();
        var identity = new TenantContext.TenantIdentity(tenantId, "acme", PlanTier.PRO);
        TenantContext.set(identity);
        when(limiter.acquire(identity)).thenReturn(new TenantRateLimiter.Decision(false, 4));
        var filter = new TenantRateLimitFilter(limiter, new ObjectMapper());
        var request = new MockHttpServletRequest("GET", "/api/v1/accounts");
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isEqualTo("4");
        assertThat(response.getContentAsString()).contains("Tenant request limit exceeded");
        assertThat(chain.getRequest()).isNull();
    }
}
