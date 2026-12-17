package com.tenantly.crm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.domain.Account;
import com.tenantly.crm.domain.CustomFieldDefinition;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.CustomFieldType;
import com.tenantly.crm.repository.CustomFieldDefinitionRepository;
import com.tenantly.crm.security.JwtProperties;
import com.tenantly.crm.tenancy.TenantContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class CustomFieldRecordQueryServiceTest {
    @Mock EntityManager entityManager;
    @Mock CustomFieldDefinitionRepository definitions;
    @Mock CustomFieldValidationService validation;
    @Mock Query query;
    KeysetCursorCodec cursorCodec;
    CustomFieldRecordQueryService service;
    UUID tenantId;

    @BeforeEach void setUp() {
        tenantId = UUID.randomUUID();
        TenantContext.set(new TenantContext.TenantIdentity(tenantId, "tenant", com.tenantly.crm.domain.PlanTier.PRO));
        ObjectMapper mapper = new ObjectMapper();
        cursorCodec = new KeysetCursorCodec(mapper, new JwtProperties(
            "dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdG9rZW4tc2lnbmluZy1hdC1sZWFzdC0yNTYtYml0cw==",
            900, 3600, "test"));
        service = new CustomFieldRecordQueryService(entityManager, definitions, validation, mapper, cursorCodec);
    }

    @AfterEach void cleanUp() { TenantContext.clear(); }

    @Test void customFilterUsesTenantDefinitionAndBoundJsonValue() {
        var field = new CustomFieldDefinition(UUID.randomUUID(), tenantId, UUID.randomUUID(), UUID.randomUUID(),
            CustomFieldObjectType.ACCOUNT, "region", "Region", CustomFieldType.TEXT, false, List.of(), Map.of());
        when(definitions.findByTenantIdAndObjectTypeAndFieldKey(tenantId, CustomFieldObjectType.ACCOUNT, "region"))
            .thenReturn(Optional.of(field));
        when(validation.validateFilterValue(field, "West")).thenReturn("West");
        when(entityManager.createNativeQuery(anyString(), eq(Account.class))).thenReturn(query);
        when(query.setParameter(anyString(), any())).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of());

        when(query.setMaxResults(51)).thenReturn(query);
        assertThat(service.page(CustomFieldObjectType.ACCOUNT, Account.class,
            null, null, "region", "West", null, Sort.Direction.ASC, null, 50).items()).isEmpty();

        verify(definitions).findByTenantIdAndObjectTypeAndFieldKey(tenantId, CustomFieldObjectType.ACCOUNT, "region");
        verify(query).setParameter("tenantId", tenantId);
        verify(query).setParameter("filterJson", "{\"region\":\"West\"}");
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(entityManager).createNativeQuery(sql.capture(), eq(Account.class));
        assertThat(sql.getValue()).contains("where tenant_id = :tenantId and deleted_at is null")
            .contains("custom_fields @> cast(:filterJson as jsonb)");
    }

    @Test void cannotFilterUsingAnotherTenantsDefinition() {
        when(definitions.findByTenantIdAndObjectTypeAndFieldKey(tenantId, CustomFieldObjectType.ACCOUNT, "private_key"))
            .thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.page(CustomFieldObjectType.ACCOUNT, Account.class,
            null, null, "private_key", "secret", null, Sort.Direction.ASC, null, 50))
            .isInstanceOf(com.tenantly.crm.web.error.InvalidCustomFieldException.class)
            .hasMessageContaining("Unknown custom field");
        verify(definitions).findByTenantIdAndObjectTypeAndFieldKey(tenantId, CustomFieldObjectType.ACCOUNT, "private_key");
    }

    @Test void keysetCursorContinuesByCreatedAtAndIdAndIsSigned() {
        Account first = org.mockito.Mockito.mock(Account.class);
        Account second = org.mockito.Mockito.mock(Account.class);
        Instant createdAt = Instant.parse("2026-12-17T12:00:00Z");
        UUID firstId = UUID.randomUUID();
        when(first.getCreatedAt()).thenReturn(createdAt);
        when(first.getId()).thenReturn(firstId);
        when(query.setParameter(anyString(), any())).thenReturn(query);
        when(query.setMaxResults(2)).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(first, second), List.of());
        when(entityManager.createNativeQuery(anyString(), eq(Account.class))).thenReturn(query);

        var firstPage = service.page(CustomFieldObjectType.ACCOUNT, Account.class, null, null,
            null, null, null, Sort.Direction.ASC, null, 1);
        assertThat(firstPage.items()).containsExactly(first);
        assertThat(firstPage.nextCursor()).isNotBlank();

        var nextPage = service.page(CustomFieldObjectType.ACCOUNT, Account.class, null, null,
            null, null, null, Sort.Direction.ASC, firstPage.nextCursor(), 1);
        assertThat(nextPage.items()).isEmpty();
        assertThat(nextPage.nextCursor()).isNull();

        verify(entityManager, times(2)).createNativeQuery(anyString(), eq(Account.class));
        verify(query).setParameter("cursorCreatedAt", createdAt);
        verify(query).setParameter("cursorRecordId", firstId);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> cursorCodec.decode(firstPage.nextCursor() + "x", "different-query"))
            .isInstanceOf(com.tenantly.crm.web.error.InvalidCustomFieldException.class);
    }
}
