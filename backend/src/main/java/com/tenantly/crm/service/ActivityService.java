package com.tenantly.crm.service;

import com.tenantly.crm.domain.Activity;
import com.tenantly.crm.domain.CrmEntityType;
import com.tenantly.crm.repository.AccountRepository;
import com.tenantly.crm.repository.ActivityRepository;
import com.tenantly.crm.repository.ContactRepository;
import com.tenantly.crm.repository.LeadRepository;
import com.tenantly.crm.repository.OpportunityRepository;
import com.tenantly.crm.security.SecurityUtils;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.ActivityRequest;
import com.tenantly.crm.web.dto.ActivityResponse;
import com.tenantly.crm.web.error.ResourceNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityService {

    private final ActivityRepository activityRepository;
    private final AccountRepository accountRepository;
    private final ContactRepository contactRepository;
    private final LeadRepository leadRepository;
    private final OpportunityRepository opportunityRepository;
    private final AuditLogService auditLogService;

    public ActivityService(
        ActivityRepository activityRepository,
        AccountRepository accountRepository,
        ContactRepository contactRepository,
        LeadRepository leadRepository,
        OpportunityRepository opportunityRepository,
        AuditLogService auditLogService
    ) {
        this.activityRepository = activityRepository;
        this.accountRepository = accountRepository;
        this.contactRepository = contactRepository;
        this.leadRepository = leadRepository;
        this.opportunityRepository = opportunityRepository;
        this.auditLogService = auditLogService;
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    @Transactional
    public ActivityResponse create(ActivityRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        UUID userId = SecurityUtils.currentUserId();
        verifyTargetExistsInTenant(request.entityType(), request.entityId(), tenantId);

        Activity activity = new Activity(
            UUID.randomUUID(),
            tenantId,
            userId,
            userId,
            request.entityType(),
            request.entityId(),
            request.activityType(),
            request.subject().trim(),
            request.occurredAt()
        );
        activity.setBody(request.body());
        Activity saved = activityRepository.save(activity);
        auditLogService.record(request.entityType(), request.entityId(), "ACTIVITY_ADDED",
            Map.of("activityId", saved.getId().toString(), "type", saved.getActivityType().name()));
        return ActivityResponse.from(saved);
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public List<ActivityResponse> listForEntity(CrmEntityType entityType, UUID entityId) {
        UUID tenantId = TenantContext.requireTenantId();
        verifyTargetExistsInTenant(entityType, entityId, tenantId);
        return activityRepository
            .findAllByTenantIdAndEntityTypeAndEntityIdOrderByOccurredAtDescIdDesc(tenantId, entityType, entityId)
            .stream()
            .map(ActivityResponse::from)
            .toList();
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER')")
    @Transactional
    public void delete(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        Activity activity = activityRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Activity not found"));
        activity.softDelete(Instant.now());
        activityRepository.save(activity);
    }

    private void verifyTargetExistsInTenant(CrmEntityType entityType, UUID entityId, UUID tenantId) {
        boolean exists = switch (entityType) {
            case ACCOUNT -> accountRepository.findByIdAndTenantId(entityId, tenantId).isPresent();
            case CONTACT -> contactRepository.findByIdAndTenantId(entityId, tenantId).isPresent();
            case LEAD -> leadRepository.findByIdAndTenantId(entityId, tenantId).isPresent();
            case OPPORTUNITY -> opportunityRepository.findByIdAndTenantId(entityId, tenantId).isPresent();
        };
        if (!exists) {
            throw new ResourceNotFoundException("Target " + entityType + " not found");
        }
    }
}
