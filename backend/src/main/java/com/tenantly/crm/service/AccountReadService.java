package com.tenantly.crm.service;

import com.tenantly.crm.repository.AccountRepository;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.AccountResponse;
import com.tenantly.crm.web.error.ResourceNotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Isolates the database transaction so cache hits do not acquire a PostgreSQL connection. */
@Service
public class AccountReadService {
    private final AccountRepository accounts;

    public AccountReadService(AccountRepository accounts) { this.accounts = accounts; }

    @Transactional(readOnly = true)
    public AccountResponse load(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        return accounts.findByIdAndTenantId(id, tenantId).map(AccountResponse::from)
            .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }
}
