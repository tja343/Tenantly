package com.tenantly.crm.repository;

import com.tenantly.crm.domain.CustomFieldDefinition;
import com.tenantly.crm.domain.CustomFieldObjectType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomFieldDefinitionRepository extends JpaRepository<CustomFieldDefinition, UUID> {
    List<CustomFieldDefinition> findAllByTenantIdAndObjectTypeOrderByCreatedAtAscIdAsc(
        UUID tenantId, CustomFieldObjectType objectType);

    Optional<CustomFieldDefinition> findByIdAndTenantId(UUID id, UUID tenantId);
    Optional<CustomFieldDefinition> findByTenantIdAndObjectTypeAndFieldKey(
        UUID tenantId, CustomFieldObjectType objectType, String fieldKey);
    boolean existsByTenantIdAndObjectTypeAndFieldKey(UUID tenantId, CustomFieldObjectType objectType, String fieldKey);
}
