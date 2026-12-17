package com.tenantly.crm.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.tenantly.crm.domain.Account;
import com.tenantly.crm.domain.TenantScopedEntity;
import java.util.UUID;
import org.hibernate.Session;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import jakarta.persistence.EntityManager;
import java.util.Map;

@DataJpaTest
@ActiveProfiles("test")
class TenantFilterIntegrationTest {
    @Autowired AccountRepository accounts;
    @Autowired EntityManager entityManager;

    @Test
    void hibernateFilterHidesRowsOutsideBoundTenantEvenForRepositoryQueries() {
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        Account a = accounts.saveAndFlush(new Account(UUID.randomUUID(), tenantA, owner, owner, "A"));
        a.setCustomFields(Map.of("region", "West", "seat_count", 12));
        accounts.saveAndFlush(a);
        accounts.saveAndFlush(new Account(UUID.randomUUID(), tenantB, owner, owner, "B"));
        entityManager.clear();
        entityManager.unwrap(Session.class).enableFilter(TenantScopedEntity.TENANT_FILTER)
            .setParameter(TenantScopedEntity.TENANT_ID_PARAM, tenantA);

        assertThat(accounts.findAll()).extracting(Account::getName).containsExactly("A");
        assertThat(accounts.findAll().getFirst().getCustomFields()).containsEntry("region", "West").containsEntry("seat_count", 12);
        assertThat(accounts.findByIdAndTenantId(a.getId(), tenantB)).isEmpty();
    }
}
