package com.tenantly.crm.repository;

import com.tenantly.crm.domain.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    @Query("SELECT rt FROM RefreshToken rt JOIN FETCH rt.user u JOIN FETCH u.tenant WHERE rt.tokenHash = :tokenHash")
    Optional<RefreshToken> findByTokenHashWithUserAndTenant(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.revokedAt = :now WHERE rt.user.id = :userId AND rt.tenantId = :tenantId AND rt.revokedAt IS NULL")
    int revokeAllActiveTokensForUser(
        @Param("tenantId") UUID tenantId,
        @Param("userId") UUID userId,
        @Param("now") Instant now
    );
}
