package com.tenantly.crm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tenantly.crm.domain.CustomFieldDefinition;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.CustomFieldType;
import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.domain.Role;
import com.tenantly.crm.repository.AccountRepository;
import com.tenantly.crm.repository.ContactRepository;
import com.tenantly.crm.repository.CustomFieldDefinitionRepository;
import com.tenantly.crm.repository.LeadRepository;
import com.tenantly.crm.repository.OpportunityRepository;
import com.tenantly.crm.security.TenantlyPrincipal;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.CreateCustomFieldDefinitionRequest;
import com.tenantly.crm.web.error.ResourceNotFoundException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class CustomFieldDefinitionServiceTest {
    @Mock CustomFieldDefinitionRepository definitions;
    @Mock CustomFieldValidationService validation;
    @Mock AccountRepository accounts;
    @Mock ContactRepository contacts;
    @Mock LeadRepository leads;
    @Mock OpportunityRepository opportunities;
    @Mock TenantCacheService cache;
    @Mock CustomFieldDefinitionReadService readService;
    CustomFieldDefinitionService service;
    UUID tenantId;
    UUID actorId;

    @BeforeEach void setUp() {
        tenantId = UUID.randomUUID(); actorId = UUID.randomUUID();
        TenantContext.set(new TenantContext.TenantIdentity(tenantId, "acme", PlanTier.PRO));
        var principal = new TenantlyPrincipal(actorId, tenantId, "acme", "admin@example.test", Role.TENANT_ADMIN, PlanTier.PRO);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
            principal, "", principal.authorities()));
        service = new CustomFieldDefinitionService(definitions, validation, accounts, contacts, leads, opportunities,
            cache, readService);
    }

    @AfterEach void cleanUp() { TenantContext.clear(); SecurityContextHolder.clearContext(); }

    @Test void createsDefinitionUsingAuthenticatedTenantAndActor() {
        when(definitions.existsByTenantIdAndObjectTypeAndFieldKey(tenantId, CustomFieldObjectType.ACCOUNT, "region"))
            .thenReturn(false);
        when(validation.validateOptions(CustomFieldType.PICKLIST, List.of("West", "East")))
            .thenReturn(List.of("West", "East"));
        when(validation.validateRules(CustomFieldType.PICKLIST, null, null, null)).thenReturn(Map.of());
        when(definitions.save(any(CustomFieldDefinition.class))).thenAnswer(call -> call.getArgument(0));

        var result = service.create(new CreateCustomFieldDefinitionRequest(CustomFieldObjectType.ACCOUNT,
            "region", "Region", CustomFieldType.PICKLIST, true, List.of("West", "East"), null, null, null));

        assertThat(result.tenantId()).isEqualTo(tenantId);
        assertThat(result.fieldKey()).isEqualTo("region");
        assertThat(result.picklistOptions()).containsExactly("West", "East");
        verify(definitions).existsByTenantIdAndObjectTypeAndFieldKey(tenantId, CustomFieldObjectType.ACCOUNT, "region");
    }

    @Test void recordFromAnotherTenantCannotBeUpdated() {
        UUID definitionId = UUID.randomUUID();
        when(definitions.findByIdAndTenantId(definitionId, tenantId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.update(definitionId,
            new com.tenantly.crm.web.dto.UpdateCustomFieldDefinitionRequest("Private", false, List.of(), null, null, null)))
            .isInstanceOf(ResourceNotFoundException.class);
        verify(definitions).findByIdAndTenantId(definitionId, tenantId);
    }
}
