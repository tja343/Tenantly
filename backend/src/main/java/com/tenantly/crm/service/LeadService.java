package com.tenantly.crm.service;

import com.tenantly.crm.domain.Account;
import com.tenantly.crm.domain.Contact;
import com.tenantly.crm.domain.CrmEntityType;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.Lead;
import com.tenantly.crm.domain.LeadStatus;
import com.tenantly.crm.domain.Opportunity;
import com.tenantly.crm.domain.OpportunityStage;
import com.tenantly.crm.repository.AccountRepository;
import com.tenantly.crm.repository.ContactRepository;
import com.tenantly.crm.repository.LeadRepository;
import com.tenantly.crm.repository.OpportunityRepository;
import com.tenantly.crm.security.SecurityUtils;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.AccountResponse;
import com.tenantly.crm.web.dto.ContactResponse;
import com.tenantly.crm.web.dto.ConvertLeadRequest;
import com.tenantly.crm.web.dto.ConvertLeadResponse;
import com.tenantly.crm.web.dto.LeadRequest;
import com.tenantly.crm.web.dto.LeadResponse;
import com.tenantly.crm.web.dto.OpportunityResponse;
import com.tenantly.crm.web.error.ConflictException;
import com.tenantly.crm.web.error.ResourceNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeadService {

    private final LeadRepository leadRepository;
    private final AccountRepository accountRepository;
    private final ContactRepository contactRepository;
    private final OpportunityRepository opportunityRepository;
    private final AuditLogService auditLogService;
    private final CustomFieldValidationService customFieldValidation;
    private final CustomFieldRecordQueryService customFieldQuery;

    public LeadService(
        LeadRepository leadRepository,
        AccountRepository accountRepository,
        ContactRepository contactRepository,
        OpportunityRepository opportunityRepository,
        AuditLogService auditLogService,
        CustomFieldValidationService customFieldValidation,
        CustomFieldRecordQueryService customFieldQuery
    ) {
        this.leadRepository = leadRepository;
        this.accountRepository = accountRepository;
        this.contactRepository = contactRepository;
        this.opportunityRepository = opportunityRepository;
        this.auditLogService = auditLogService;
        this.customFieldValidation = customFieldValidation;
        this.customFieldQuery = customFieldQuery;
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    @Transactional
    public LeadResponse create(LeadRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        UUID userId = SecurityUtils.currentUserId();

        Lead lead = new Lead(
            UUID.randomUUID(),
            tenantId,
            userId,
            userId,
            request.firstName().trim(),
            request.lastName().trim(),
            request.company().trim()
        );
        applyFields(lead, request);
        lead.setCustomFields(customFieldValidation.validate(tenantId, CustomFieldObjectType.LEAD, request.customFields()));
        Lead saved = leadRepository.save(lead);
        auditLogService.record(CrmEntityType.LEAD, saved.getId(), "CREATE", Map.of("company", saved.getCompany()));
        return LeadResponse.from(saved);
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public List<LeadResponse> list(LeadStatus status, String filterField, String filterValue, String sortField,
        Sort.Direction direction) {
        UUID tenantId = TenantContext.requireTenantId();
        if (customFieldQuery.requested(filterField, filterValue, sortField)) {
            return customFieldQuery.search(CustomFieldObjectType.LEAD, Lead.class,
                    filterField, filterValue, sortField, direction).stream()
                .filter(lead -> status == null || status == lead.getStatus())
                .map(LeadResponse::from).toList();
        }
        List<Lead> leads = status != null
            ? leadRepository.findAllByTenantIdAndStatusOrderByCreatedAtDescIdDesc(tenantId, status)
            : leadRepository.findAllByTenantIdOrderByCreatedAtDescIdDesc(tenantId);
        return leads.stream().map(LeadResponse::from).toList();
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public LeadResponse get(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        Lead lead = leadRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Lead not found"));
        return LeadResponse.from(lead);
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    @Transactional
    public LeadResponse update(UUID id, LeadRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        Lead lead = leadRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Lead not found"));
        SecurityUtils.assertCanModify(lead);
        if (lead.getStatus() == LeadStatus.CONVERTED) {
            throw new ConflictException("Converted leads cannot be edited");
        }

        lead.setFirstName(request.firstName().trim());
        lead.setLastName(request.lastName().trim());
        lead.setCompany(request.company().trim());
        applyFields(lead, request);
        if (request.customFields() != null) {
            lead.setCustomFields(customFieldValidation.validate(tenantId, CustomFieldObjectType.LEAD, request.customFields()));
        }
        Lead saved = leadRepository.save(lead);
        auditLogService.record(CrmEntityType.LEAD, saved.getId(), "UPDATE", Map.of("status", saved.getStatus().name()));
        return LeadResponse.from(saved);
    }

    /**
     * Atomically converts a Lead into an Account, Contact, and optional Opportunity
     * within a single database transaction.
     */
    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    @Transactional
    public ConvertLeadResponse convert(UUID id, ConvertLeadRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        UUID actorId = SecurityUtils.currentUserId();

        Lead lead = leadRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Lead not found"));
        SecurityUtils.assertCanModify(lead);

        if (lead.getStatus() == LeadStatus.CONVERTED) {
            throw new ConflictException("Lead has already been converted");
        }

        Account account = accountRepository.save(new Account(
            UUID.randomUUID(),
            tenantId,
            lead.getOwnerId(),
            actorId,
            lead.getCompany()
        ));

        Contact contact = new Contact(
            UUID.randomUUID(),
            tenantId,
            lead.getOwnerId(),
            actorId,
            lead.getFirstName(),
            lead.getLastName()
        );
        contact.setAccountId(account.getId());
        contact.setEmail(lead.getEmail());
        contact.setPhone(lead.getPhone());
        contact.setTitle(lead.getTitle());
        contact = contactRepository.save(contact);

        Opportunity opportunity = null;
        if (request != null && request.createOpportunity()) {
            String oppName = (request.opportunityName() != null && !request.opportunityName().isBlank())
                ? request.opportunityName().trim()
                : lead.getCompany() + " - New Opportunity";
            Opportunity opp = new Opportunity(
                UUID.randomUUID(),
                tenantId,
                lead.getOwnerId(),
                actorId,
                account.getId(),
                oppName
            );
            opp.setPrimaryContactId(contact.getId());
            opp.setStage(OpportunityStage.QUALIFICATION);
            opp.setProbability(OpportunityStage.QUALIFICATION.defaultProbability());
            opp.setAmount(request.opportunityAmount());
            opp.setCloseDate(request.closeDate());
            opportunity = opportunityRepository.save(opp);
        }

        Instant now = Instant.now();
        lead.markConverted(account.getId(), contact.getId(), opportunity != null ? opportunity.getId() : null, now);
        leadRepository.save(lead);

        auditLogService.record(CrmEntityType.LEAD, lead.getId(), "CONVERT", Map.of(
            "accountId", account.getId().toString(),
            "contactId", contact.getId().toString(),
            "opportunityId", opportunity != null ? opportunity.getId().toString() : "none"
        ));

        return new ConvertLeadResponse(
            lead.getId(),
            AccountResponse.from(account),
            ContactResponse.from(contact),
            opportunity != null ? OpportunityResponse.from(opportunity) : null,
            now
        );
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER')")
    @Transactional
    public void delete(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        Lead lead = leadRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Lead not found"));
        lead.softDelete(Instant.now());
        leadRepository.save(lead);
        auditLogService.record(CrmEntityType.LEAD, lead.getId(), "DELETE", Map.of());
    }

    private void applyFields(Lead lead, LeadRequest request) {
        lead.setEmail(request.email());
        lead.setPhone(request.phone());
        lead.setTitle(request.title());
        lead.setSource(request.source());
        if (request.status() != null && request.status() != LeadStatus.CONVERTED) {
            lead.setStatus(request.status());
        }
    }
}
