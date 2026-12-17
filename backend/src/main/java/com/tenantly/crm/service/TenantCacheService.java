package com.tenantly.crm.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.config.TenantCacheProperties;
import com.tenantly.crm.domain.CustomFieldObjectType;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import io.micrometer.core.instrument.MeterRegistry;

@Service
public class TenantCacheService {
    private static final Logger log = LoggerFactory.getLogger(TenantCacheService.class);
    private static final String KEY_PREFIX = "tenantly";
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final TenantCacheProperties properties;
    private final MeterRegistry meters;

    public TenantCacheService(StringRedisTemplate redis, ObjectMapper objectMapper,
        TenantCacheProperties properties, MeterRegistry meters) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.meters = meters;
    }

    public <T> T getOrLoad(String cacheName, String key, TypeReference<T> type, Duration ttl, Supplier<T> loader) {
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) {
                try {
                    T value = objectMapper.readValue(cached, type);
                    meter(cacheName, "hit");
                    return value;
                } catch (JsonProcessingException ex) {
                    log.warn("Discarding unreadable Redis value for cache {}", cacheName);
                    evict(key);
                }
            }
        } catch (DataAccessException ex) {
            log.debug("Redis cache read failed for {}: {}", cacheName, ex.getMessage());
        }

        meter(cacheName, "miss");
        T value = loader.get();
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(value), ttl);
        } catch (DataAccessException | JsonProcessingException ex) {
            log.debug("Redis cache write failed for {}: {}", cacheName, ex.getMessage());
        }
        return value;
    }

    public String accountKey(UUID tenantId, UUID accountId) {
        return KEY_PREFIX + ":{" + tenantId + "}:account:" + accountId;
    }

    public String definitionsKey(UUID tenantId, CustomFieldObjectType objectType) {
        return KEY_PREFIX + ":{" + tenantId + "}:custom-fields:" + objectType.name();
    }

    public Duration accountDetailsTtl() { return properties.accountDetailsTtl(); }
    public Duration customFieldDefinitionsTtl() { return properties.customFieldDefinitionsTtl(); }

    public void evictAccount(UUID tenantId, UUID accountId) {
        evict(accountKey(tenantId, accountId));
    }

    public void evictDefinitions(UUID tenantId, CustomFieldObjectType objectType) {
        evict(definitionsKey(tenantId, objectType));
    }

    private void evict(String key) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { deleteKey(key); }
            });
        } else {
            deleteKey(key);
        }
    }

    private void deleteKey(String key) {
        try { redis.delete(key); }
        catch (DataAccessException ex) { log.debug("Redis cache eviction failed: {}", ex.getMessage()); }
    }

    private void meter(String cacheName, String result) {
        meters.counter("tenantly.cache.requests", "cache", cacheName, "result", result).increment();
    }
}
