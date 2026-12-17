package com.tenantly.crm.service;

import com.tenantly.crm.domain.Account;
import com.tenantly.crm.domain.Contact;
import com.tenantly.crm.domain.CustomFieldDefinition;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.Lead;
import com.tenantly.crm.domain.Opportunity;
import com.tenantly.crm.repository.AccountRepository;
import com.tenantly.crm.repository.ContactRepository;
import com.tenantly.crm.repository.CustomFieldDefinitionRepository;
import com.tenantly.crm.repository.LeadRepository;
import com.tenantly.crm.repository.OpportunityRepository;
import com.tenantly.crm.security.SecurityUtils;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.CreateCustomFieldDefinitionRequest;
import com.tenantly.crm.web.dto.CustomFieldDefinitionResponse;
import com.tenantly.crm.web.dto.UpdateCustomFieldDefinitionRequest;
import com.tenantly.crm.web.error.ConflictException;
import com.tenantly.crm.web.error.ResourceNotFoundException;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomFieldDefinitionService {
    private final CustomFieldDefinitionRepository definitions;
    private final CustomFieldValidationService validation;
    private final AccountRepository accounts;
    private final ContactRepository contacts;
    private final LeadRepository leads;
    private final OpportunityRepository opportunities;
    private final TenantCacheService cache;
    private final CustomFieldDefinitionReadService readService;

    public CustomFieldDefinitionService(CustomFieldDefinitionRepository definitions,
        CustomFieldValidationService validation, AccountRepository accounts, ContactRepository contacts,
        LeadRepository leads, OpportunityRepository opportunities, TenantCacheService cache,
        CustomFieldDefinitionReadService readService) {
        this.definitions = definitions;
        this.validation = validation;
        this.accounts = accounts;
        this.contacts = contacts;
        this.leads = leads;
        this.opportunities = opportunities;
        this.cache = cache;
        this.readService = readService;
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER')")
    @Transactional
    public CustomFieldDefinitionResponse create(CreateCustomFieldDefinitionRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        UUID actorId = SecurityUtils.currentUserId();
        String key = request.fieldKey().trim();
        if (definitions.existsByTenantIdAndObjectTypeAndFieldKey(tenantId, request.objectType(), key)) {
            throw new ConflictException("A custom field with this key already exists for the object");
        }
        var options = validation.validateOptions(request.fieldType(), request.picklistOptions());
        var rules = validation.validateRules(request.fieldType(), request.maxLength(), request.min(), request.max());
        CustomFieldDefinition definition = definitions.save(new CustomFieldDefinition(UUID.randomUUID(), tenantId,
            actorId, actorId, request.objectType(), key, request.label().trim(), request.fieldType(),
            request.required(), options, rules));
        cache.evictDefinitions(tenantId, request.objectType());
        return CustomFieldDefinitionResponse.from(definition);
    }

    @PreAuthorize("isAuthenticated()")
    public List<CustomFieldDefinitionResponse> list(CustomFieldObjectType objectType) {
        UUID tenantId = TenantContext.requireTenantId();
        return cache.getOrLoad("custom-field-definitions", cache.definitionsKey(tenantId, objectType),
            new TypeReference<List<CustomFieldDefinitionResponse>>() { }, cache.customFieldDefinitionsTtl(),
            () -> readService.load(tenantId, objectType));
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER')")
    @Transactional
    public CustomFieldDefinitionResponse update(UUID id, UpdateCustomFieldDefinitionRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        CustomFieldDefinition definition = find(id, tenantId);
        var options = validation.validateOptions(definition.getFieldType(), request.picklistOptions());
        var rules = validation.validateRules(definition.getFieldType(), request.maxLength(), request.min(), request.max());
        definition.update(request.label().trim(), request.required(), options, rules);
        CustomFieldDefinitionResponse updated = CustomFieldDefinitionResponse.from(definitions.save(definition));
        cache.evictDefinitions(tenantId, definition.getObjectType());
        return updated;
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER')")
    @Transactional
    public void delete(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        CustomFieldDefinition definition = find(id, tenantId);
        String fieldKey = definition.getFieldKey();
        switch (definition.getObjectType()) {
            case ACCOUNT -> accounts.findAllByTenantIdOrderByCreatedAtDescIdDesc(tenantId).forEach(record -> remove(record, fieldKey, accounts::save));
            case CONTACT -> contacts.findAllByTenantIdOrderByCreatedAtDescIdDesc(tenantId).forEach(record -> remove(record, fieldKey, contacts::save));
            case LEAD -> leads.findAllByTenantIdOrderByCreatedAtDescIdDesc(tenantId).forEach(record -> remove(record, fieldKey, leads::save));
            case OPPORTUNITY -> opportunities.findAllByTenantIdOrderByCreatedAtDescIdDesc(tenantId).forEach(record -> remove(record, fieldKey, opportunities::save));
        }
        definition.softDelete(java.time.Instant.now());
        definitions.save(definition);
        cache.evictDefinitions(tenantId, definition.getObjectType());
    }

    private CustomFieldDefinition find(UUID id, UUID tenantId) {
        return definitions.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Custom field definition not found"));
    }

    private <T extends com.tenantly.crm.domain.CustomFieldEntity> void remove(T entity, String key,
        java.util.function.Function<T, T> save) {
        if (entity.getCustomFields().containsKey(key)) {
            Map<String, Object> values = new java.util.LinkedHashMap<>(entity.getCustomFields());
            values.remove(key);
            entity.setCustomFields(values);
            save.apply(entity);
        }
    }
}
