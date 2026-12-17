package com.tenantly.crm.service;

import com.tenantly.crm.domain.CrmEntityType;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.Account;
import com.tenantly.crm.repository.AccountRepository;
import com.tenantly.crm.security.SecurityUtils;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.AccountRequest;
import com.tenantly.crm.web.dto.AccountResponse;
import com.tenantly.crm.web.dto.CursorPage;
import com.tenantly.crm.web.error.ResourceNotFoundException;
import com.fasterxml.jackson.core.type.TypeReference;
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
    private final TenantCacheService cache;
    private final AccountReadService accountReadService;

    public AccountService(AccountRepository accountRepository, AuditLogService auditLogService,
        CustomFieldValidationService customFieldValidation, CustomFieldRecordQueryService customFieldQuery,
        TenantCacheService cache, AccountReadService accountReadService) {
        this.accountRepository = accountRepository;
        this.auditLogService = auditLogService;
        this.customFieldValidation = customFieldValidation;
        this.customFieldQuery = customFieldQuery;
        this.cache = cache;
        this.accountReadService = accountReadService;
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
    public CursorPage<AccountResponse> list(String filterField, String filterValue, String sortField,
        Sort.Direction direction, String cursor, int pageSize) {
        CursorPage<Account> page = customFieldQuery.page(CustomFieldObjectType.ACCOUNT, Account.class,
            null, null, filterField, filterValue, sortField, direction, cursor, pageSize);
        return new CursorPage<>(page.items().stream().map(AccountResponse::from).toList(), page.nextCursor());
    }

    @PreAuthorize("isAuthenticated()")
    public AccountResponse get(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        return cache.getOrLoad("account-details", cache.accountKey(tenantId, id),
            new TypeReference<AccountResponse>() { }, cache.accountDetailsTtl(), () -> accountReadService.load(id));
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
        cache.evictAccount(tenantId, saved.getId());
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
        cache.evictAccount(tenantId, account.getId());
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
