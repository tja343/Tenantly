package com.tenantly.crm.repository;

import com.tenantly.crm.domain.User;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    @Query("SELECT u FROM User u JOIN FETCH u.tenant WHERE u.tenantId = :tenantId AND LOWER(u.email) = LOWER(:email)")
    Optional<User> findByTenantIdAndEmailWithTenant(@Param("tenantId") UUID tenantId, @Param("email") String email);

    boolean existsByTenantIdAndEmailIgnoreCase(UUID tenantId, String email);

    List<User> findAllByTenantIdOrderByCreatedAtAsc(UUID tenantId);

    Optional<User> findByIdAndTenantId(UUID id, UUID tenantId);
}
