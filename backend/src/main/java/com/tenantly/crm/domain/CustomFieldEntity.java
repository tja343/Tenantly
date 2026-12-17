package com.tenantly.crm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@MappedSuperclass
public abstract class CustomFieldEntity extends TenantScopedEntity {
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "custom_fields", nullable = false)
    private Map<String, Object> customFields = new LinkedHashMap<>();

    protected CustomFieldEntity() { }

    protected CustomFieldEntity(UUID id, UUID tenantId, UUID ownerId, UUID createdBy) {
        super(id, tenantId, ownerId, createdBy);
    }

    public Map<String, Object> getCustomFields() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(customFields));
    }

    public void setCustomFields(Map<String, Object> customFields) {
        this.customFields = customFields == null ? new LinkedHashMap<>() : new LinkedHashMap<>(customFields);
    }
}
