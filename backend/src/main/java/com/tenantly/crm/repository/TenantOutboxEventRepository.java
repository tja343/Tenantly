package com.tenantly.crm.repository;

import com.tenantly.crm.domain.TenantOutboxEvent;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantOutboxEventRepository extends JpaRepository<TenantOutboxEvent, UUID> {
    List<TenantOutboxEvent> findByTenantIdAndPublishedAtIsNullOrderByCreatedAtAsc(UUID tenantId, Pageable pageable);
    long countByTenantIdAndPublishedAtIsNull(UUID tenantId);
}
