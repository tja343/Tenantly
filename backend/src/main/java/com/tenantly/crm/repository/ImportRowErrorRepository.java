package com.tenantly.crm.repository;

import com.tenantly.crm.domain.ImportRowError;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImportRowErrorRepository extends JpaRepository<ImportRowError, UUID> {
    List<ImportRowError> findAllByTenantIdAndImportJobIdOrderByRowNumberAsc(UUID tenantId, UUID importJobId);
}
