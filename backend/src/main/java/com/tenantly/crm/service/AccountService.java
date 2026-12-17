package com.tenantly.crm.service;

import com.tenantly.crm.domain.CrmEntityType;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.Account;
import com.tenantly.crm.repository.AccountRepository;
import com.tenantly.crm.security.SecurityUtils;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.AccountRequest;
import com.tenantly.crm.web.dto.AccountResponse;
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
public class AccountService {

    private final AccountRepository accountRepository;
    private final AuditLogService auditLogService;
    private final CustomFieldValidationService customFieldValidation;
    private final CustomFieldRecordQueryService customFieldQuery;

    public AccountService(AccountRepository accountRepository, AuditLogService auditLogService,
        CustomFieldValidationService customFieldValidation, CustomFieldRecordQueryService customFieldQuery) {
        this.accountRepository = accountRepository;
        this.auditLogService = auditLogService;
        this.customFieldValidation = customFieldValidation;
        this.customFieldQuery = customFieldQuery;
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    @Transactional
    public AccountResponse create(AccountRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        UUID userId = SecurityUtils.currentUserId();

        Account account = new Account(UUID.randomUUID(), tenantId, userId, userId, request.name().trim());
        applyFields(account, request);
        account.setCustomFields(customFieldValidation.validate(tenantId, CustomFieldObjectType.ACCOUNT, request.customFields()));
        Account saved = accountRepository.save(account);
        auditLogService.record(CrmEntityType.ACCOUNT, saved.getId(), "CREATE", Map.of("name", saved.getName()));
        return AccountResponse.from(saved);
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public List<AccountResponse> list(String filterField, String filterValue, String sortField, Sort.Direction direction) {
        UUID tenantId = TenantContext.requireTenantId();
        List<Account> records = customFieldQuery.requested(filterField, filterValue, sortField)
            ? customFieldQuery.search(CustomFieldObjectType.ACCOUNT, Account.class, filterField, filterValue, sortField, direction)
            : accountRepository.findAllByTenantIdOrderByCreatedAtDescIdDesc(tenantId);
        return records
            .stream()
            .map(AccountResponse::from)
            .toList();
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public AccountResponse get(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        Account account = accountRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        return AccountResponse.from(account);
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    @Transactional
    public AccountResponse update(UUID id, AccountRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        Account account = accountRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        SecurityUtils.assertCanModify(account);

        account.setName(request.name().trim());
        applyFields(account, request);
        if (request.customFields() != null) {
            account.setCustomFields(customFieldValidation.validate(tenantId, CustomFieldObjectType.ACCOUNT, request.customFields()));
        }
        Account saved = accountRepository.save(account);
        auditLogService.record(CrmEntityType.ACCOUNT, saved.getId(), "UPDATE", Map.of("name", saved.getName()));
        return AccountResponse.from(saved);
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER')")
    @Transactional
    public void delete(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        Account account = accountRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        account.softDelete(Instant.now());
        accountRepository.save(account);
        auditLogService.record(CrmEntityType.ACCOUNT, account.getId(), "DELETE", Map.of("name", account.getName()));
    }

    private void applyFields(Account account, AccountRequest request) {
        account.setIndustry(request.industry());
        account.setWebsite(request.website());
        account.setPhone(request.phone());
        account.setAnnualRevenue(request.annualRevenue());
        account.setEmployeeCount(request.employeeCount());
        account.setBillingCity(request.billingCity());
        account.setBillingCountry(request.billingCountry());
    }
}
