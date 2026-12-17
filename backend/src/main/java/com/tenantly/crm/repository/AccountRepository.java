package com.tenantly.crm.repository;

import com.tenantly.crm.domain.Account;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByIdAndTenantId(UUID id, UUID tenantId);

    List<Account> findAllByTenantIdOrderByCreatedAtDescIdDesc(UUID tenantId);
}
