package com.tenantly.crm.repository;

import com.tenantly.crm.domain.Activity;
import com.tenantly.crm.domain.CrmEntityType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityRepository extends JpaRepository<Activity, UUID> {

    Optional<Activity> findByIdAndTenantId(UUID id, UUID tenantId);

    List<Activity> findAllByTenantIdAndEntityTypeAndEntityIdOrderByOccurredAtDescIdDesc(
        UUID tenantId,
        CrmEntityType entityType,
        UUID entityId
    );
}
