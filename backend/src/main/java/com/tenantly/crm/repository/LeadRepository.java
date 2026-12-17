package com.tenantly.crm.repository;

import com.tenantly.crm.domain.Lead;
import com.tenantly.crm.domain.LeadStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadRepository extends JpaRepository<Lead, UUID> {

    Optional<Lead> findByIdAndTenantId(UUID id, UUID tenantId);

    List<Lead> findAllByTenantIdOrderByCreatedAtDescIdDesc(UUID tenantId);

    List<Lead> findAllByTenantIdAndStatusOrderByCreatedAtDescIdDesc(UUID tenantId, LeadStatus status);
}
