package com.tenantly.crm.service;

import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.repository.CustomFieldDefinitionRepository;
import com.tenantly.crm.web.dto.CustomFieldDefinitionResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Loads definitions only on a Redis miss, keeping cached reads off the database connection pool. */
@Service
public class CustomFieldDefinitionReadService {
    private final CustomFieldDefinitionRepository definitions;

    public CustomFieldDefinitionReadService(CustomFieldDefinitionRepository definitions) {
        this.definitions = definitions;
    }

    @Transactional(readOnly = true)
    public List<CustomFieldDefinitionResponse> load(UUID tenantId, CustomFieldObjectType objectType) {
        return definitions.findAllByTenantIdAndObjectTypeOrderByCreatedAtAscIdAsc(tenantId, objectType)
            .stream().map(CustomFieldDefinitionResponse::from).toList();
    }
}
