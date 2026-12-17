package com.tenantly.crm.service;

import com.tenantly.crm.messaging.TenantEventMessage;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Delivers notification events through a replaceable stub while no email provider is configured. */
@Service
public class EmailNotificationService {
    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);
    private final MeterRegistry meters;

    public EmailNotificationService(MeterRegistry meters) { this.meters = meters; }

    public void sendStub(TenantEventMessage event) {
        log.info("Email notification stub consumed tenantId={} eventId={}", event.tenantId(), event.eventId());
        meters.counter("tenantly.notifications", "channel", "email", "result", "stubbed").increment();
    }
}
