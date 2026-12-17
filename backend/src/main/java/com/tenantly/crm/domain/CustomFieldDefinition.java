package com.tenantly.crm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "custom_field_definitions")
public class CustomFieldDefinition extends TenantScopedEntity {
    @Enumerated(EnumType.STRING)
    @Column(name = "object_type", nullable = false, length = 32)
    private CustomFieldObjectType objectType;

    @Column(name = "field_key", nullable = false, length = 64)
    private String fieldKey;

    @Column(nullable = false, length = 120)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(name = "field_type", nullable = false, length = 16)
    private CustomFieldType fieldType;

    @Column(nullable = false)
    private boolean required;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "picklist_options", nullable = false)
    private List<String> picklistOptions = List.of();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "validation_rules", nullable = false)
    private Map<String, Object> validationRules = Map.of();

    protected CustomFieldDefinition() { }

    public CustomFieldDefinition(UUID id, UUID tenantId, UUID ownerId, UUID createdBy,
        CustomFieldObjectType objectType, String fieldKey, String label, CustomFieldType fieldType,
        boolean required, List<String> picklistOptions, Map<String, Object> validationRules) {
        super(id, tenantId, ownerId, createdBy);
        this.objectType = objectType;
        this.fieldKey = fieldKey;
        this.label = label;
        this.fieldType = fieldType;
        this.required = required;
        this.picklistOptions = picklistOptions == null ? List.of() : List.copyOf(picklistOptions);
        this.validationRules = validationRules == null ? Map.of() : new LinkedHashMap<>(validationRules);
    }

    public void update(String label, boolean required, List<String> options, Map<String, Object> rules) {
        this.label = label;
        this.required = required;
        this.picklistOptions = options == null ? List.of() : List.copyOf(options);
        this.validationRules = rules == null ? Map.of() : new LinkedHashMap<>(rules);
    }

    public CustomFieldObjectType getObjectType() { return objectType; }
    public String getFieldKey() { return fieldKey; }
    public String getLabel() { return label; }
    public CustomFieldType getFieldType() { return fieldType; }
    public boolean isRequired() { return required; }
    public List<String> getPicklistOptions() { return picklistOptions; }
    public Map<String, Object> getValidationRules() { return validationRules; }
}
