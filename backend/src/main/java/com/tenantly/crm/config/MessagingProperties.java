package com.tenantly.crm.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tenantly.messaging")
public record MessagingProperties(String topic, String deadLetterTopic, Duration outboxPollInterval,
    int maxOutboxBatchSize, long maxCsvSizeBytes, boolean outboxEnabled) {
    public MessagingProperties {
        if (topic == null || topic.isBlank() || deadLetterTopic == null || deadLetterTopic.isBlank())
            throw new IllegalArgumentException("Kafka topic names are required");
        if (outboxPollInterval == null || outboxPollInterval.isNegative() || outboxPollInterval.isZero())
            throw new IllegalArgumentException("Outbox poll interval must be positive");
        if (maxOutboxBatchSize < 1 || maxCsvSizeBytes < 1)
            throw new IllegalArgumentException("Outbox batch and CSV size limits must be positive");
    }
}
