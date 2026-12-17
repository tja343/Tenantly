package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.CustomFieldDefinition;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.CustomFieldType;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CustomFieldDefinitionResponse(
    UUID id,
    UUID tenantId,
    CustomFieldObjectType objectType,
    String fieldKey,
    String label,
    CustomFieldType fieldType,
    boolean required,
    List<String> picklistOptions,
    Map<String, Object> validationRules
) {
    public static CustomFieldDefinitionResponse from(CustomFieldDefinition definition) {
        return new CustomFieldDefinitionResponse(definition.getId(), definition.getTenantId(),
            definition.getObjectType(), definition.getFieldKey(), definition.getLabel(),
            definition.getFieldType(), definition.isRequired(), definition.getPicklistOptions(),
            definition.getValidationRules());
    }
}
