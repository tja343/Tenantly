package com.tenantly.crm.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Verifies PostgreSQL's RLS behavior with the same NOBYPASSRLS role used at runtime. */
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PostgresRlsIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("tenantly")
        .withUsername("tenantly_owner")
        .withPassword("owner_test")
        .withInitScript("postgres-rls-init.sql");

    @BeforeAll
    void createPolicyAndSeedRows() throws Exception {
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();
        try (Connection c = ownerConnection(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE rls_probe (id uuid PRIMARY KEY, tenant_id uuid NOT NULL)");
            s.execute("ALTER TABLE rls_probe ENABLE ROW LEVEL SECURITY");
            s.execute("ALTER TABLE rls_probe FORCE ROW LEVEL SECURITY");
            s.execute("CREATE POLICY tenant_probe ON rls_probe USING (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid) WITH CHECK (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid)");
            s.execute("GRANT SELECT, INSERT ON rls_probe TO tenantly_app");
            try (PreparedStatement insert = c.prepareStatement("INSERT INTO rls_probe VALUES (?, ?), (?, ?)")) {
                insert.setObject(1, UUID.randomUUID()); insert.setObject(2, tenantA);
                insert.setObject(3, UUID.randomUUID()); insert.setObject(4, tenantB);
                insert.executeUpdate();
            }
        }
        tenantOne = tenantA;
        tenantTwo = tenantB;
    }

    private UUID tenantOne;
    private UUID tenantTwo;

    @Test
    void rlsScopesReadsAndRejectsCrossTenantWrites() throws Exception {
        try (Connection c = appConnection(); Statement s = c.createStatement()) {
            s.execute("BEGIN");
            try (PreparedStatement setTenant = c.prepareStatement("SELECT set_config('app.current_tenant_id', ?, true)")) {
                setTenant.setString(1, tenantOne.toString()); setTenant.execute();
            }
            try (ResultSet rs = s.executeQuery("SELECT tenant_id FROM rls_probe")) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getObject(1, UUID.class)).isEqualTo(tenantOne);
                assertThat(rs.next()).isFalse();
            }
            try (PreparedStatement insert = c.prepareStatement("INSERT INTO rls_probe VALUES (?, ?)")) {
                insert.setObject(1, UUID.randomUUID()); insert.setObject(2, tenantTwo);
                org.assertj.core.api.Assertions.assertThatThrownBy(insert::executeUpdate)
                    .isInstanceOf(java.sql.SQLException.class);
            }
            s.execute("ROLLBACK");
        }
    }

    private Connection ownerConnection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private Connection appConnection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), "tenantly_app", "tenantly_app_test");
    }
}
