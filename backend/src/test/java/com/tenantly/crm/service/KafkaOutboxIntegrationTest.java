package com.tenantly.crm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.config.MessagingProperties;
import com.tenantly.crm.domain.TenantOutboxEvent;
import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.repository.TenantOutboxEventRepository;
import com.tenantly.crm.tenancy.TenantContext;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class KafkaOutboxIntegrationTest {
    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:3.9.0"));

    private final UUID tenantId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();

    @AfterEach void clearTenant() { TenantContext.clear(); }

    @Test void outboxPublisherEmitsTenantEnvelopeToKafka() throws Exception {
        String topic = "tenantly-test-events";
        try (AdminClient admin = AdminClient.create(Map.of("bootstrap.servers", KAFKA.getBootstrapServers()))) {
            admin.createTopics(List.of(new NewTopic(topic, 1, (short) 1))).all().get(10, TimeUnit.SECONDS);
        }
        Map<String, Object> producerConfig = Map.of(
            ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
            ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
            ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        var producerFactory = new DefaultKafkaProducerFactory<String, String>(producerConfig);
        var kafkaTemplate = new KafkaTemplate<>(producerFactory);
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
            ConsumerConfig.GROUP_ID_CONFIG, "outbox-integration-test",
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
            ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
            ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of(topic));
            TenantOutboxEvent event = new TenantOutboxEvent(eventId, tenantId, actorId, actorId,
                "AUDIT_LOG_CREATED", "{\"action\":\"CREATE\"}");
            TenantOutboxEventRepository repository = mock(TenantOutboxEventRepository.class);
            when(repository.findByTenantIdAndPublishedAtIsNullOrderByCreatedAtAsc(
                org.mockito.ArgumentMatchers.eq(tenantId), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of(event));
            TenantContext.set(new TenantContext.TenantIdentity(tenantId, "tenant", PlanTier.PRO));
            var publisher = new TenantOutboxBatchPublisher(repository, kafkaTemplate, new ObjectMapper(),
                new MessagingProperties(topic, topic + ".dlt", Duration.ofSeconds(1), 10, 1024, true));

            publisher.publishTenantBatch();
            var records = consumer.poll(Duration.ofSeconds(10));

            assertThat(records.count()).isEqualTo(1);
            assertThat(records.iterator().next().key()).isEqualTo(tenantId.toString());
            assertThat(records.iterator().next().value()).contains(eventId.toString(), tenantId.toString(), "AUDIT_LOG_CREATED");
            assertThat(event.getPublishedAt()).isNotNull();
        } finally {
            producerFactory.destroy();
        }
    }
}
