package com.tenantly.crm.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tenantly.cache")
public record TenantCacheProperties(Duration accountDetailsTtl, Duration customFieldDefinitionsTtl) { }
