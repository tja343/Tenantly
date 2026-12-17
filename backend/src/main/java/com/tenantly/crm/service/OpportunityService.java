package com.tenantly.crm.service;

import com.tenantly.crm.domain.CrmEntityType;
import com.tenantly.crm.domain.Contact;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.Opportunity;
import com.tenantly.crm.domain.OpportunityStage;
import com.tenantly.crm.repository.AccountRepository;
import com.tenantly.crm.repository.ContactRepository;
import com.tenantly.crm.repository.OpportunityRepository;
import com.tenantly.crm.security.SecurityUtils;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.OpportunityRequest;
import com.tenantly.crm.web.dto.OpportunityResponse;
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
public class OpportunityService {

    private final OpportunityRepository opportunityRepository;
    private final AccountRepository accountRepository;
    private final ContactRepository contactRepository;
    private final AuditLogService auditLogService;
    private final CustomFieldValidationService customFieldValidation;
    private final CustomFieldRecordQueryService customFieldQuery;

    public OpportunityService(
        OpportunityRepository opportunityRepository,
        AccountRepository accountRepository,
        ContactRepository contactRepository,
        AuditLogService auditLogService,
        CustomFieldValidationService customFieldValidation,
        CustomFieldRecordQueryService customFieldQuery
    ) {
        this.opportunityRepository = opportunityRepository;
        this.accountRepository = accountRepository;
        this.contactRepository = contactRepository;
        this.auditLogService = auditLogService;
        this.customFieldValidation = customFieldValidation;
        this.customFieldQuery = customFieldQuery;
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    @Transactional
    public OpportunityResponse create(OpportunityRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        UUID userId = SecurityUtils.currentUserId();
        verifyLinksInTenant(request.accountId(), request.primaryContactId(), tenantId);

        Opportunity opportunity = new Opportunity(
            UUID.randomUUID(),
            tenantId,
            userId,
            userId,
            request.accountId(),
            request.name().trim()
        );
        applyFields(opportunity, request);
        opportunity.setCustomFields(customFieldValidation.validate(tenantId, CustomFieldObjectType.OPPORTUNITY, request.customFields()));
        Opportunity saved = opportunityRepository.save(opportunity);
        auditLogService.record(CrmEntityType.OPPORTUNITY, saved.getId(), "CREATE",
            Map.of("name", saved.getName(), "stage", saved.getStage().name()));
        return OpportunityResponse.from(saved);
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public List<OpportunityResponse> list(OpportunityStage stage, UUID accountId, String filterField, String filterValue,
        String sortField, Sort.Direction direction) {
        UUID tenantId = TenantContext.requireTenantId();
        if (customFieldQuery.requested(filterField, filterValue, sortField)) {
            return customFieldQuery.search(CustomFieldObjectType.OPPORTUNITY, Opportunity.class,
                    filterField, filterValue, sortField, direction).stream()
                .filter(item -> stage == null || stage == item.getStage())
                .filter(item -> accountId == null || accountId.equals(item.getAccountId()))
                .map(OpportunityResponse::from).toList();
        }
        List<Opportunity> items;
        if (stage != null && accountId != null) {
            items = opportunityRepository.findAllByTenantIdAndStageAndAccountIdOrderByCreatedAtDescIdDesc(
                tenantId, stage, accountId);
        } else if (stage != null) {
            items = opportunityRepository.findAllByTenantIdAndStageOrderByCreatedAtDescIdDesc(tenantId, stage);
        } else if (accountId != null) {
            items = opportunityRepository.findAllByTenantIdAndAccountIdOrderByCreatedAtDescIdDesc(tenantId, accountId);
        } else {
            items = opportunityRepository.findAllByTenantIdOrderByCreatedAtDescIdDesc(tenantId);
        }
        return items.stream().map(OpportunityResponse::from).toList();
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public OpportunityResponse get(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        Opportunity opportunity = opportunityRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found"));
        return OpportunityResponse.from(opportunity);
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    @Transactional
    public OpportunityResponse update(UUID id, OpportunityRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        Opportunity opportunity = opportunityRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found"));
        SecurityUtils.assertCanModify(opportunity);
        verifyLinksInTenant(request.accountId(), request.primaryContactId(), tenantId);

        OpportunityStage previousStage = opportunity.getStage();
        opportunity.setAccountId(request.accountId());
        opportunity.setName(request.name().trim());
        applyFields(opportunity, request);
        if (request.customFields() != null) {
            opportunity.setCustomFields(customFieldValidation.validate(tenantId, CustomFieldObjectType.OPPORTUNITY, request.customFields()));
        }
        Opportunity saved = opportunityRepository.save(opportunity);

        String action = previousStage != saved.getStage() ? "STAGE_CHANGE" : "UPDATE";
        auditLogService.record(CrmEntityType.OPPORTUNITY, saved.getId(), action,
            Map.of("from", previousStage.name(), "to", saved.getStage().name()));
        return OpportunityResponse.from(saved);
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    @Transactional
    public OpportunityResponse updateStage(UUID id, OpportunityStage stage) {
        UUID tenantId = TenantContext.requireTenantId();
        Opportunity opportunity = opportunityRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found"));
        SecurityUtils.assertCanModify(opportunity);

        OpportunityStage previousStage = opportunity.getStage();
        opportunity.setStage(stage);
        opportunity.setProbability(stage.defaultProbability());
        Opportunity saved = opportunityRepository.save(opportunity);
        auditLogService.record(CrmEntityType.OPPORTUNITY, saved.getId(), "STAGE_CHANGE",
            Map.of("from", previousStage.name(), "to", saved.getStage().name()));
        return OpportunityResponse.from(saved);
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER')")
    @Transactional
    public void delete(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        Opportunity opportunity = opportunityRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found"));
        opportunity.softDelete(Instant.now());
        opportunityRepository.save(opportunity);
        auditLogService.record(CrmEntityType.OPPORTUNITY, opportunity.getId(), "DELETE", Map.of());
    }

    private void verifyLinksInTenant(UUID accountId, UUID contactId, UUID tenantId) {
        if (accountRepository.findByIdAndTenantId(accountId, tenantId).isEmpty()) {
            throw new ResourceNotFoundException("Referenced account not found");
        }
        if (contactId != null) {
            Contact contact = contactRepository.findByIdAndTenantId(contactId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Referenced contact not found"));
            if (!accountId.equals(contact.getAccountId())) {
                throw new ResourceNotFoundException("Referenced contact is not associated with the account");
            }
        }
    }

    private void applyFields(Opportunity opportunity, OpportunityRequest request) {
        OpportunityStage targetStage = request.stage() != null ? request.stage() : opportunity.getStage();
        opportunity.setPrimaryContactId(request.primaryContactId());
        opportunity.setStage(targetStage);
        opportunity.setAmount(request.amount());
        opportunity.setProbability(request.probability() != null ? request.probability() : targetStage.defaultProbability());
        opportunity.setCloseDate(request.closeDate());
        opportunity.setDescription(request.description());
    }
}
