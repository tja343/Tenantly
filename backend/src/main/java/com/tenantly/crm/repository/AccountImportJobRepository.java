package com.tenantly.crm.repository;

import com.tenantly.crm.domain.AccountImportJob;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountImportJobRepository extends JpaRepository<AccountImportJob, UUID> {
    Optional<AccountImportJob> findByIdAndTenantId(UUID id, UUID tenantId);
}
