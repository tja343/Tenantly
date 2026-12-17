package com.tenantly.crm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.domain.Account;
import com.tenantly.crm.domain.CustomFieldDefinition;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.CustomFieldType;
import com.tenantly.crm.repository.CustomFieldDefinitionRepository;
import com.tenantly.crm.tenancy.TenantContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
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
    CustomFieldRecordQueryService service;
    UUID tenantId;

    @BeforeEach void setUp() {
        tenantId = UUID.randomUUID();
        TenantContext.set(new TenantContext.TenantIdentity(tenantId, "tenant", com.tenantly.crm.domain.PlanTier.PRO));
        service = new CustomFieldRecordQueryService(entityManager, definitions, validation, new ObjectMapper());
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

        assertThat(service.search(CustomFieldObjectType.ACCOUNT, Account.class,
            "region", "West", null, Sort.Direction.ASC)).isEmpty();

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
        assertThatThrownBy(() -> service.search(CustomFieldObjectType.ACCOUNT, Account.class,
            "private_key", "secret", null, Sort.Direction.ASC))
            .isInstanceOf(com.tenantly.crm.web.error.InvalidCustomFieldException.class)
            .hasMessageContaining("Unknown custom field");
        verify(definitions).findByTenantIdAndObjectTypeAndFieldKey(tenantId, CustomFieldObjectType.ACCOUNT, "private_key");
    }
}
