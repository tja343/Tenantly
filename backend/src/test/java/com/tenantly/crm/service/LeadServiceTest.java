package com.tenantly.crm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tenantly.crm.domain.Lead;
import com.tenantly.crm.domain.LeadStatus;
import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.domain.Role;
import com.tenantly.crm.repository.AccountRepository;
import com.tenantly.crm.repository.ContactRepository;
import com.tenantly.crm.repository.LeadRepository;
import com.tenantly.crm.repository.OpportunityRepository;
import com.tenantly.crm.security.TenantlyPrincipal;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.error.ConflictException;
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
class LeadServiceTest {
    @Mock LeadRepository leads;
    @Mock AccountRepository accounts;
    @Mock ContactRepository contacts;
    @Mock OpportunityRepository opportunities;
    @Mock AuditLogService auditLogs;
    @Mock CustomFieldValidationService customFieldValidation;
    @Mock CustomFieldRecordQueryService customFieldQuery;
    LeadService service;
    UUID tenantId;
    UUID userId;

    @BeforeEach void setUp() {
        tenantId = UUID.randomUUID(); userId = UUID.randomUUID();
        TenantContext.set(new TenantContext.TenantIdentity(tenantId, "tenant", PlanTier.PRO));
        var principal = new TenantlyPrincipal(userId, tenantId, "tenant", "rep@example.test", Role.SALES_REP, PlanTier.PRO);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, "", principal.authorities()));
        service = new LeadService(leads, accounts, contacts, opportunities, auditLogs, customFieldValidation, customFieldQuery);
    }

    @AfterEach void cleanUp() { TenantContext.clear(); SecurityContextHolder.clearContext(); }

    @Test void createScopesNewLeadToCurrentTenantAndOwner() {
        when(leads.save(org.mockito.ArgumentMatchers.any(Lead.class))).thenAnswer(call -> call.getArgument(0));
        var response = service.create(new com.tenantly.crm.web.dto.LeadRequest(
            "Ada", "Lovelace", "ada@example.test", null, "Analytical Engines", null, "Referral", null));
        assertThat(response.tenantId()).isEqualTo(tenantId);
        assertThat(response.ownerId()).isEqualTo(userId);
        assertThat(response.status()).isEqualTo(LeadStatus.NEW);
    }

    @Test void getUsesCurrentTenantInRepositoryLookup() {
        UUID leadId = UUID.randomUUID();
        when(leads.findByIdAndTenantId(leadId, tenantId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(leadId))
            .isInstanceOf(com.tenantly.crm.web.error.ResourceNotFoundException.class);
        verify(leads).findByIdAndTenantId(leadId, tenantId);
    }

    @Test void convertedLeadCannotBeConvertedTwice() {
        UUID leadId = UUID.randomUUID();
        Lead lead = new Lead(leadId, tenantId, userId, userId, "Ada", "Lovelace", "Analytical Engines");
        lead.markConverted(UUID.randomUUID(), UUID.randomUUID(), null, java.time.Instant.now());
        when(leads.findByIdAndTenantId(leadId, tenantId)).thenReturn(Optional.of(lead));
        assertThatThrownBy(() -> service.convert(leadId, new com.tenantly.crm.web.dto.ConvertLeadRequest(false, null, null, null)))
            .isInstanceOf(ConflictException.class);
    }
}
