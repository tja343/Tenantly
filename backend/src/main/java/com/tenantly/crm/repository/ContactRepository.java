package com.tenantly.crm.repository;

import com.tenantly.crm.domain.Contact;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactRepository extends JpaRepository<Contact, UUID> {

    Optional<Contact> findByIdAndTenantId(UUID id, UUID tenantId);

    List<Contact> findAllByTenantIdOrderByCreatedAtDescIdDesc(UUID tenantId);

    List<Contact> findAllByTenantIdAndAccountIdOrderByCreatedAtDescIdDesc(UUID tenantId, UUID accountId);
}
