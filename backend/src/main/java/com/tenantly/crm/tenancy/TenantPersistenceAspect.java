package com.tenantly.crm.tenancy;

import com.tenantly.crm.domain.TenantScopedEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.sql.PreparedStatement;
import java.util.UUID;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.hibernate.Session;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs inside the active transaction (order > EnableTransactionManagement order=0)
 * to enforce dual-layer tenant isolation whenever a tenant is bound in {@link TenantContext}:
 * 1) Enables Hibernate's {@code tenantFilter} on the JPA Session.
 * 2) Sets PostgreSQL's transaction-local {@code app.current_tenant_id} GUC via {@code set_config(..., true)}
 *    so PostgreSQL Row-Level Security policies enforce isolation even for native/PK queries.
 */
@Aspect
@Order(10)
@Component
public class TenantPersistenceAspect {

    @PersistenceContext
    private EntityManager entityManager;

    @Before("within(com.tenantly.crm.service..*) && (@annotation(org.springframework.transaction.annotation.Transactional) || @within(org.springframework.transaction.annotation.Transactional))")
    public void bindTenantToPersistenceSession() {
        TenantContext.get().ifPresent(identity -> bindTenant(identity.tenantId()));
    }

    private void bindTenant(UUID tenantId) {
        Session session = entityManager.unwrap(Session.class);
        session.enableFilter(TenantScopedEntity.TENANT_FILTER)
            .setParameter(TenantScopedEntity.TENANT_ID_PARAM, tenantId);

        session.doWork(connection -> {
            String product = connection.getMetaData().getDatabaseProductName();
            if ("PostgreSQL".equalsIgnoreCase(product)) {
                try (PreparedStatement ps = connection.prepareStatement("SELECT set_config('app.current_tenant_id', ?, true)")) {
                    ps.setString(1, tenantId.toString());
                    ps.execute();
                }
            }
        });
    }
}
