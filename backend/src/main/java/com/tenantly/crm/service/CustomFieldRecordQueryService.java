package com.tenantly.crm.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.domain.CustomFieldDefinition;
import com.tenantly.crm.domain.CustomFieldEntity;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.CustomFieldType;
import com.tenantly.crm.repository.CustomFieldDefinitionRepository;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.CursorPage;
import com.tenantly.crm.web.error.InvalidCustomFieldException;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds tenant-scoped keyset queries; object names and SQL fragments are all server-controlled. */
@Service
public class CustomFieldRecordQueryService {
    private static final int MAX_PAGE_SIZE = 100;
    private final EntityManager entityManager;
    private final CustomFieldDefinitionRepository definitions;
    private final CustomFieldValidationService validation;
    private final ObjectMapper objectMapper;
    private final KeysetCursorCodec cursorCodec;

    public CustomFieldRecordQueryService(EntityManager entityManager, CustomFieldDefinitionRepository definitions,
        CustomFieldValidationService validation, ObjectMapper objectMapper, KeysetCursorCodec cursorCodec) {
        this.entityManager = entityManager;
        this.definitions = definitions;
        this.validation = validation;
        this.objectMapper = objectMapper;
        this.cursorCodec = cursorCodec;
    }

    @Transactional(readOnly = true)
    public <T extends CustomFieldEntity> CursorPage<T> page(CustomFieldObjectType objectType, Class<T> entityType,
        UUID accountId, String standardStatus, String filterField, String filterValue, String sortField,
        Sort.Direction direction, String cursorToken, int pageSize) {
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new InvalidCustomFieldException("pageSize must be between 1 and " + MAX_PAGE_SIZE);
        }
        if ((filterField == null) != (filterValue == null)) {
            throw new InvalidCustomFieldException("filterField and filterValue must be provided together");
        }
        UUID tenantId = TenantContext.requireTenantId();
        Sort.Direction safeDirection = direction == null ? Sort.Direction.ASC : direction;
        CustomFieldDefinition filterDefinition = filterField == null ? null
            : findDefinition(tenantId, objectType, filterField);
        Object typedFilter = filterDefinition == null ? null : validation.validateFilterValue(filterDefinition, filterValue);
        CustomFieldDefinition sortDefinition = sortField == null ? null
            : findDefinition(tenantId, objectType, sortField);
        String fingerprint = fingerprint(tenantId, objectType, accountId, standardStatus, filterField, filterValue,
            sortField, sortField == null ? null : safeDirection.name());
        KeysetCursorCodec.Cursor cursor = cursorToken == null ? null : cursorCodec.decode(cursorToken, fingerprint);

        String table = tableFor(objectType);
        StringBuilder sql = new StringBuilder("select * from ").append(table)
            .append(" where tenant_id = :tenantId and deleted_at is null");
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("tenantId", tenantId);
        if (accountId != null && (objectType == CustomFieldObjectType.CONTACT || objectType == CustomFieldObjectType.OPPORTUNITY)) {
            sql.append(" and account_id = :accountId");
            parameters.put("accountId", accountId);
        }
        if (standardStatus != null && objectType == CustomFieldObjectType.LEAD) {
            sql.append(" and status = :standardStatus");
            parameters.put("standardStatus", standardStatus);
        }
        if (standardStatus != null && objectType == CustomFieldObjectType.OPPORTUNITY) {
            sql.append(" and stage = :standardStatus");
            parameters.put("standardStatus", standardStatus);
        }
        String filterJson = null;
        if (filterDefinition != null) {
            try {
                filterJson = objectMapper.writeValueAsString(Map.of(filterField, typedFilter));
            } catch (JsonProcessingException ex) {
                throw new InvalidCustomFieldException("Could not encode custom-field filter value");
            }
            sql.append(" and custom_fields @> cast(:filterJson as jsonb)");
            parameters.put("filterJson", filterJson);
        }

        String sortExpression = sortDefinition == null ? null : sortExpression(sortDefinition);
        if (cursor != null) {
            appendKeysetPredicate(sql, parameters, cursor, sortDefinition, sortExpression, safeDirection);
        }
        if (sortDefinition == null) {
            sql.append(" order by created_at desc, id desc");
        } else {
            sql.append(" order by ").append(sortExpression).append(' ').append(safeDirection.name())
                .append(" nulls last, created_at desc, id desc");
            parameters.put("sortField", sortField);
        }

        var query = entityManager.createNativeQuery(sql.toString(), entityType);
        parameters.forEach(query::setParameter);
        query.setMaxResults(pageSize + 1);
        @SuppressWarnings("unchecked")
        List<T> fetched = query.getResultList();
        boolean hasMore = fetched.size() > pageSize;
        List<T> items = hasMore ? fetched.subList(0, pageSize) : fetched;
        String nextCursor = hasMore && !items.isEmpty()
            ? encodeCursor(items.getLast(), fingerprint, sortField)
            : null;
        return new CursorPage<>(items, nextCursor);
    }

    private void appendKeysetPredicate(StringBuilder sql, Map<String, Object> parameters,
        KeysetCursorCodec.Cursor cursor, CustomFieldDefinition sortDefinition, String sortExpression,
        Sort.Direction direction) {
        Instant createdAt;
        UUID recordId;
        try {
            createdAt = Instant.parse(cursor.createdAt());
            recordId = UUID.fromString(cursor.recordId());
        } catch (RuntimeException ex) {
            throw new InvalidCustomFieldException("Invalid or expired pagination cursor");
        }
        parameters.put("cursorCreatedAt", createdAt);
        parameters.put("cursorRecordId", recordId);
        String createdAtTie = "(created_at < :cursorCreatedAt OR (created_at = :cursorCreatedAt AND id < :cursorRecordId))";
        if (sortDefinition == null) {
            sql.append(" and ").append(createdAtTie);
            return;
        }
        sql.append(" and (");
        if (cursor.sortValue() == null) {
            sql.append('(').append(sortExpression).append(" is null AND ").append(createdAtTie).append(')');
        } else {
            String comparator = direction == Sort.Direction.ASC ? ">" : "<";
            sql.append('(').append(sortExpression).append(" is null OR (")
                .append(sortExpression).append(" is not null AND (")
                .append(sortExpression).append(' ').append(comparator).append(" :cursorSortValue OR (")
                .append(sortExpression).append(" = :cursorSortValue AND ").append(createdAtTie).append("))))");
            Object value = sortDefinition.getFieldType() == CustomFieldType.NUMBER
                ? new BigDecimal(cursor.sortValue()) : cursor.sortValue();
            parameters.put("cursorSortValue", value);
        }
        sql.append(')');
        parameters.put("sortField", sortDefinition.getFieldKey());
    }

    private String encodeCursor(CustomFieldEntity lastItem, String fingerprint, String sortField) {
        String sortValue = sortField == null ? null : stringify(lastItem.getCustomFields().get(sortField));
        return cursorCodec.encode(new KeysetCursorCodec.Cursor(fingerprint, lastItem.getCreatedAt().toString(),
            lastItem.getId().toString(), sortValue));
    }

    private String stringify(Object value) { return value == null ? null : value.toString(); }

    private String sortExpression(CustomFieldDefinition definition) {
        return definition.getFieldType() == CustomFieldType.NUMBER
            ? "nullif(custom_fields ->> :sortField, '')::numeric"
            : "custom_fields ->> :sortField";
    }

    private String tableFor(CustomFieldObjectType objectType) {
        return switch (objectType) {
            case ACCOUNT -> "accounts";
            case CONTACT -> "contacts";
            case LEAD -> "leads";
            case OPPORTUNITY -> "opportunities";
        };
    }

    private CustomFieldDefinition findDefinition(UUID tenantId, CustomFieldObjectType objectType, String key) {
        if (key == null || !key.matches("^[a-z][a-z0-9_]{0,63}$")) {
            throw new InvalidCustomFieldException("Invalid custom field key");
        }
        return definitions.findByTenantIdAndObjectTypeAndFieldKey(tenantId, objectType, key)
            .orElseThrow(() -> new InvalidCustomFieldException("Unknown custom field: " + key));
    }

    private String fingerprint(UUID tenantId, CustomFieldObjectType objectType, UUID accountId,
        String standardStatus, String filterField, String filterValue, String sortField, String direction) {
        try {
            byte[] signature = objectMapper.writeValueAsBytes(new QuerySignature(tenantId, objectType, accountId,
                standardStatus, filterField, filterValue, sortField, direction));
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(signature));
        } catch (Exception ex) {
            throw new IllegalStateException("Could not create pagination cursor fingerprint", ex);
        }
    }

    private record QuerySignature(UUID tenantId, CustomFieldObjectType objectType, UUID accountId,
        String standardStatus, String filterField, String filterValue, String sortField, String direction) { }
}
