package com.tenantly.crm.repository;

import com.tenantly.crm.domain.Opportunity;
import com.tenantly.crm.domain.OpportunityStage;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OpportunityRepository extends JpaRepository<Opportunity, UUID> {

    Optional<Opportunity> findByIdAndTenantId(UUID id, UUID tenantId);

    List<Opportunity> findAllByTenantIdOrderByCreatedAtDescIdDesc(UUID tenantId);

    List<Opportunity> findAllByTenantIdAndStageOrderByCreatedAtDescIdDesc(UUID tenantId, OpportunityStage stage);

    List<Opportunity> findAllByTenantIdAndStageAndAccountIdOrderByCreatedAtDescIdDesc(
        UUID tenantId,
        OpportunityStage stage,
        UUID accountId
    );

    List<Opportunity> findAllByTenantIdAndAccountIdOrderByCreatedAtDescIdDesc(UUID tenantId, UUID accountId);
}
