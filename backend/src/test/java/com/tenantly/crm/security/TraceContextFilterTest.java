package com.tenantly.crm.security;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TraceContextFilterTest {
    private final TraceContextFilter filter = new TraceContextFilter();

    @AfterEach void clearMdc() { MDC.clear(); }

    @Test void acceptsSafeTraceIdAndRemovesRequestMdcAfterResponse() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/accounts");
        request.addHeader(TraceContextFilter.HEADER, "support-42.worker_7");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (incoming, outgoing) -> assertThat(MDC.get(TraceContextFilter.MDC_KEY))
            .isEqualTo("support-42.worker_7");

        filter.doFilter(request, response, chain);

        assertThat(response.getHeader(TraceContextFilter.HEADER)).isEqualTo("support-42.worker_7");
        assertThat(MDC.get(TraceContextFilter.MDC_KEY)).isNull();
    }

    @Test void replacesMalformedTraceIdWithGeneratedUuid() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/accounts");
        request.addHeader(TraceContextFilter.HEADER, "bad trace id");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (incoming, outgoing) -> { });

        assertThat(UUID.fromString(response.getHeader(TraceContextFilter.HEADER))).isNotNull();
    }
}
