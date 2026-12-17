package com.tenantly.crm.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.domain.CustomFieldDefinition;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.CustomFieldType;
import com.tenantly.crm.repository.CustomFieldDefinitionRepository;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.error.InvalidCustomFieldException;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Executes the optional JSONB search path; table names are supplied only by CRM services. */
@Service
public class CustomFieldRecordQueryService {
    private final EntityManager entityManager;
    private final CustomFieldDefinitionRepository definitions;
    private final CustomFieldValidationService validation;
    private final ObjectMapper objectMapper;

    public CustomFieldRecordQueryService(EntityManager entityManager, CustomFieldDefinitionRepository definitions,
        CustomFieldValidationService validation, ObjectMapper objectMapper) {
        this.entityManager = entityManager;
        this.definitions = definitions;
        this.validation = validation;
        this.objectMapper = objectMapper;
    }

    public boolean requested(String filterField, String filterValue, String sortField) {
        if ((filterField == null) != (filterValue == null)) {
            throw new InvalidCustomFieldException("filterField and filterValue must be provided together");
        }
        return filterField != null || sortField != null;
    }

    @Transactional(readOnly = true)
    public <T> List<T> search(CustomFieldObjectType objectType, Class<T> entityType,
        String filterField, String filterValue, String sortField, Sort.Direction direction) {
        UUID tenantId = TenantContext.requireTenantId();
        String tableName = switch (objectType) {
            case ACCOUNT -> "accounts";
            case CONTACT -> "contacts";
            case LEAD -> "leads";
            case OPPORTUNITY -> "opportunities";
        };
        StringBuilder sql = new StringBuilder("select * from ").append(tableName)
            .append(" where tenant_id = :tenantId and deleted_at is null");
        CustomFieldDefinition filterDefinition = null;
        String filterJson = null;
        if (filterField != null) {
            filterDefinition = findDefinition(tenantId, objectType, filterField);
            Object typedValue = validation.validateFilterValue(filterDefinition, filterValue);
            try {
                filterJson = objectMapper.writeValueAsString(Map.of(filterField, typedValue));
            } catch (JsonProcessingException ex) {
                throw new InvalidCustomFieldException("Could not encode custom-field filter value");
            }
            sql.append(" and custom_fields @> cast(:filterJson as jsonb)");
        }

        CustomFieldDefinition sortDefinition = null;
        if (sortField != null) {
            sortDefinition = findDefinition(tenantId, objectType, sortField);
        }
        if (sortDefinition == null) {
            sql.append(" order by created_at desc, id desc");
        } else {
            String valueExpression = sortDefinition.getFieldType() == CustomFieldType.NUMBER
                ? "nullif(custom_fields ->> :sortField, '')::numeric"
                : "custom_fields ->> :sortField";
            sql.append(" order by ").append(valueExpression).append(' ')
                .append(direction == null ? Sort.Direction.ASC.name() : direction.name())
                .append(" nulls last, created_at desc, id desc");
        }

        var query = entityManager.createNativeQuery(sql.toString(), entityType).setParameter("tenantId", tenantId);
        if (filterJson != null) query.setParameter("filterJson", filterJson);
        if (sortDefinition != null) query.setParameter("sortField", sortField);
        @SuppressWarnings("unchecked")
        List<T> results = query.getResultList();
        return results;
    }

    private CustomFieldDefinition findDefinition(UUID tenantId, CustomFieldObjectType objectType, String key) {
        if (key == null || !key.matches("^[a-z][a-z0-9_]{0,63}$")) {
            throw new InvalidCustomFieldException("Invalid custom field key");
        }
        return definitions.findByTenantIdAndObjectTypeAndFieldKey(tenantId, objectType, key)
            .orElseThrow(() -> new InvalidCustomFieldException("Unknown custom field: " + key));
    }
}
