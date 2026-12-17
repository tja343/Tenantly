package com.tenantly.crm.service;

import com.tenantly.crm.domain.Contact;
import com.tenantly.crm.domain.CrmEntityType;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.repository.AccountRepository;
import com.tenantly.crm.repository.ContactRepository;
import com.tenantly.crm.security.SecurityUtils;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.ContactRequest;
import com.tenantly.crm.web.dto.ContactResponse;
import com.tenantly.crm.web.error.ResourceNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContactService {

    private final ContactRepository contactRepository;
    private final AccountRepository accountRepository;
    private final AuditLogService auditLogService;
    private final CustomFieldValidationService customFieldValidation;
    private final CustomFieldRecordQueryService customFieldQuery;

    public ContactService(
        ContactRepository contactRepository,
        AccountRepository accountRepository,
        AuditLogService auditLogService,
        CustomFieldValidationService customFieldValidation,
        CustomFieldRecordQueryService customFieldQuery
    ) {
        this.contactRepository = contactRepository;
        this.accountRepository = accountRepository;
        this.auditLogService = auditLogService;
        this.customFieldValidation = customFieldValidation;
        this.customFieldQuery = customFieldQuery;
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    @Transactional
    public ContactResponse create(ContactRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        UUID userId = SecurityUtils.currentUserId();
        verifyAccountInTenant(request.accountId(), tenantId);

        Contact contact = new Contact(
            UUID.randomUUID(),
            tenantId,
            userId,
            userId,
            request.firstName().trim(),
            request.lastName().trim()
        );
        applyFields(contact, request);
        contact.setCustomFields(customFieldValidation.validate(tenantId, CustomFieldObjectType.CONTACT, request.customFields()));
        Contact saved = contactRepository.save(contact);
        auditLogService.record(CrmEntityType.CONTACT, saved.getId(), "CREATE",
            Map.of("name", saved.getFirstName() + " " + saved.getLastName()));
        return ContactResponse.from(saved);
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public List<ContactResponse> list(UUID accountId, String filterField, String filterValue, String sortField,
        Sort.Direction direction) {
        UUID tenantId = TenantContext.requireTenantId();
        if (customFieldQuery.requested(filterField, filterValue, sortField)) {
            return customFieldQuery.search(CustomFieldObjectType.CONTACT, Contact.class,
                    filterField, filterValue, sortField, direction).stream()
                .filter(contact -> accountId == null || accountId.equals(contact.getAccountId()))
                .map(ContactResponse::from).toList();
        }
        List<Contact> contacts = accountId != null
            ? contactRepository.findAllByTenantIdAndAccountIdOrderByCreatedAtDescIdDesc(tenantId, accountId)
            : contactRepository.findAllByTenantIdOrderByCreatedAtDescIdDesc(tenantId);
        return contacts.stream().map(ContactResponse::from).toList();
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public ContactResponse get(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        Contact contact = contactRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Contact not found"));
        return ContactResponse.from(contact);
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    @Transactional
    public ContactResponse update(UUID id, ContactRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        Contact contact = contactRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Contact not found"));
        SecurityUtils.assertCanModify(contact);
        verifyAccountInTenant(request.accountId(), tenantId);

        contact.setFirstName(request.firstName().trim());
        contact.setLastName(request.lastName().trim());
        applyFields(contact, request);
        if (request.customFields() != null) {
            contact.setCustomFields(customFieldValidation.validate(tenantId, CustomFieldObjectType.CONTACT, request.customFields()));
        }
        Contact saved = contactRepository.save(contact);
        auditLogService.record(CrmEntityType.CONTACT, saved.getId(), "UPDATE",
            Map.of("name", saved.getFirstName() + " " + saved.getLastName()));
        return ContactResponse.from(saved);
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER')")
    @Transactional
    public void delete(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        Contact contact = contactRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Contact not found"));
        contact.softDelete(Instant.now());
        contactRepository.save(contact);
        auditLogService.record(CrmEntityType.CONTACT, contact.getId(), "DELETE", Map.of());
    }

    private void verifyAccountInTenant(UUID accountId, UUID tenantId) {
        if (accountId != null && accountRepository.findByIdAndTenantId(accountId, tenantId).isEmpty()) {
            throw new ResourceNotFoundException("Referenced account not found");
        }
    }

    private void applyFields(Contact contact, ContactRequest request) {
        contact.setAccountId(request.accountId());
        contact.setEmail(request.email());
        contact.setPhone(request.phone());
        contact.setTitle(request.title());
    }
}
