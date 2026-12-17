package com.tenantly.crm.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Logs measured Postgres plans against the Phase 3 and Phase 4 index sets. */
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PostgresKeysetPlanIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("tenantly_perf")
        .withUsername("tenantly_owner")
        .withPassword("owner_test");

    private UUID tenantId;
    private UUID userId;

    @BeforeAll
    void seedRepresentativeRows() throws Exception {
        flyway(MigrationVersion.fromVersion("3")).migrate();
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        try (Connection connection = ownerConnection()) {
            try (PreparedStatement tenant = connection.prepareStatement(
                "INSERT INTO tenants (id, name, slug) VALUES (?, 'Plan Test', 'plan-test')")) {
                tenant.setObject(1, tenantId); tenant.executeUpdate();
            }
            try (PreparedStatement user = connection.prepareStatement(
                "INSERT INTO users (id, tenant_id, email, password_hash, full_name, role) " +
                    "VALUES (?, ?, 'plan@example.test', 'hash', 'Plan Test', 'TENANT_ADMIN')")) {
                user.setObject(1, userId); user.setObject(2, tenantId); user.executeUpdate();
            }
            try (PreparedStatement seed = connection.prepareStatement("""
                INSERT INTO accounts (id, tenant_id, owner_id, name, created_at, updated_at, created_by, deleted_at)
                SELECT gen_random_uuid(), ?, ?, 'Account ' || g,
                    TIMESTAMPTZ '2020-01-01 00:00:00+00' + g * INTERVAL '1 second', NOW(), ?,
                    CASE WHEN g % 4 = 0 THEN NOW() ELSE NULL END
                FROM generate_series(1, 100000) AS g
                """)) {
                seed.setObject(1, tenantId); seed.setObject(2, userId); seed.setObject(3, userId);
                seed.executeUpdate();
            }
            try (Statement statement = connection.createStatement()) { statement.execute("ANALYZE accounts"); }
        }
    }

    @Test
    void reportsBeforeAndAfterKeysetPlans() throws Exception {
        String before = explainAccountKeysetQuery();
        flyway(MigrationVersion.LATEST).migrate();
        try (Connection connection = ownerConnection(); Statement statement = connection.createStatement()) {
            statement.execute("ANALYZE accounts");
        }
        String after = explainAccountKeysetQuery();

        System.out.println("Phase 4 account keyset plan BEFORE V4 indexes:\n" + before);
        System.out.println("Phase 4 account keyset plan AFTER V4 indexes:\n" + after);
        assertThat(before).contains("idx_accounts_tenant_active");
        assertThat(after).contains("idx_accounts_tenant_created_keyset");
    }

    private String explainAccountKeysetQuery() throws Exception {
        StringBuilder plan = new StringBuilder();
        try (Connection connection = ownerConnection();
             PreparedStatement statement = connection.prepareStatement("""
                 EXPLAIN (ANALYZE, BUFFERS, FORMAT TEXT)
                 SELECT id, name, created_at FROM accounts
                 WHERE tenant_id = ? AND deleted_at IS NULL
                 ORDER BY created_at DESC, id DESC
                 LIMIT 50
                 """)) {
            statement.setObject(1, tenantId);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) plan.append(results.getString(1)).append('\n');
            }
        }
        return plan.toString();
    }

    private Flyway flyway(MigrationVersion target) {
        return Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
            .locations("classpath:db/migration").target(target).load();
    }

    private Connection ownerConnection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
