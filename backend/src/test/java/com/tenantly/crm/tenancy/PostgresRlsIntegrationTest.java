package com.tenantly.crm.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Runs real migrations, then checks RLS using the runtime NOBYPASSRLS role. */
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PostgresRlsIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("tenantly")
        .withUsername("tenantly_owner")
        .withPassword("owner_test")
        .withInitScript("postgres-rls-init.sql");

    private UUID tenantOne;
    private UUID tenantTwo;
    private UUID userForTenantTwo;

    @BeforeAll
    void migrateAndSeedRows() throws Exception {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
            .locations("classpath:db/migration").load().migrate();
        tenantOne = UUID.randomUUID();
        tenantTwo = UUID.randomUUID();
        UUID userOne = UUID.randomUUID();
        userForTenantTwo = UUID.randomUUID();
        try (Connection connection = ownerConnection()) {
            insertTenant(connection, tenantOne, "tenant-a");
            insertTenant(connection, tenantTwo, "tenant-b");
            insertUser(connection, userOne, tenantOne, "a@example.test");
            insertUser(connection, userForTenantTwo, tenantTwo, "b@example.test");
            insertAccount(connection, UUID.randomUUID(), tenantOne, userOne, "A account");
            insertAccount(connection, UUID.randomUUID(), tenantTwo, userForTenantTwo, "B account");
            insertCustomDefinition(connection, UUID.randomUUID(), tenantOne, userOne);
            insertCustomDefinition(connection, UUID.randomUUID(), tenantTwo, userForTenantTwo);
            insertAsyncRows(connection, tenantOne, userOne);
            insertAsyncRows(connection, tenantTwo, userForTenantTwo);
        }
    }

    @Test
    void actualMigrationPoliciesScopeReadsAndRejectCrossTenantWrites() throws Exception {
        try (Connection connection = appConnection(); Statement statement = connection.createStatement()) {
            statement.execute("BEGIN");
            try (PreparedStatement setTenant = connection.prepareStatement(
                "SELECT set_config('app.current_tenant_id', ?, true)")) {
                setTenant.setString(1, tenantOne.toString());
                setTenant.execute();
            }
            try (ResultSet accounts = statement.executeQuery("SELECT tenant_id FROM accounts ORDER BY name")) {
                assertThat(accounts.next()).isTrue();
                assertThat(accounts.getObject(1, UUID.class)).isEqualTo(tenantOne);
                assertThat(accounts.next()).isFalse();
            }
            try (ResultSet definitions = statement.executeQuery("SELECT tenant_id FROM custom_field_definitions")) {
                assertThat(definitions.next()).isTrue();
                assertThat(definitions.getObject(1, UUID.class)).isEqualTo(tenantOne);
                assertThat(definitions.next()).isFalse();
            }
            try (ResultSet outbox = statement.executeQuery("SELECT tenant_id FROM tenant_outbox_events")) {
                assertThat(outbox.next()).isTrue();
                assertThat(outbox.getObject(1, UUID.class)).isEqualTo(tenantOne);
                assertThat(outbox.next()).isFalse();
            }
            try (ResultSet jobs = statement.executeQuery("SELECT tenant_id FROM import_jobs")) {
                assertThat(jobs.next()).isTrue();
                assertThat(jobs.getObject(1, UUID.class)).isEqualTo(tenantOne);
                assertThat(jobs.next()).isFalse();
            }
            try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO accounts (id, tenant_id, owner_id, name, created_by) VALUES (?, ?, ?, ?, ?)")) {
                insert.setObject(1, UUID.randomUUID());
                insert.setObject(2, tenantTwo);
                insert.setObject(3, userForTenantTwo);
                insert.setString(4, "Cross tenant");
                insert.setObject(5, userForTenantTwo);
                org.assertj.core.api.Assertions.assertThatThrownBy(insert::executeUpdate)
                    .isInstanceOf(java.sql.SQLException.class);
            }
            statement.execute("ROLLBACK");
        }
    }

    private void insertTenant(Connection connection, UUID id, String slug) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO tenants (id, name, slug) VALUES (?, ?, ?)")) {
            statement.setObject(1, id);
            statement.setString(2, slug);
            statement.setString(3, slug);
            statement.executeUpdate();
        }
    }

    private void insertUser(Connection connection, UUID id, UUID tenantId, String email) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO users (id, tenant_id, email, password_hash, full_name, role) " +
                "VALUES (?, ?, ?, 'hash', 'Test User', 'TENANT_ADMIN')")) {
            statement.setObject(1, id);
            statement.setObject(2, tenantId);
            statement.setString(3, email);
            statement.executeUpdate();
        }
    }

    private void insertAccount(Connection connection, UUID id, UUID tenantId, UUID ownerId, String name) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO accounts (id, tenant_id, owner_id, name, created_by) VALUES (?, ?, ?, ?, ?)")) {
            statement.setObject(1, id);
            statement.setObject(2, tenantId);
            statement.setObject(3, ownerId);
            statement.setString(4, name);
            statement.setObject(5, ownerId);
            statement.executeUpdate();
        }
    }

    private void insertCustomDefinition(Connection connection, UUID id, UUID tenantId, UUID ownerId) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO custom_field_definitions " +
                "(id, tenant_id, owner_id, object_type, field_key, label, field_type, created_by) " +
                "VALUES (?, ?, ?, 'ACCOUNT', 'territory', 'Territory', 'TEXT', ?)")) {
            statement.setObject(1, id);
            statement.setObject(2, tenantId);
            statement.setObject(3, ownerId);
            statement.setObject(4, ownerId);
            statement.executeUpdate();
        }
    }

    private void insertAsyncRows(Connection connection, UUID tenantId, UUID ownerId) throws Exception {
        UUID jobId = UUID.randomUUID();
        try (PreparedStatement outbox = connection.prepareStatement(
            "INSERT INTO tenant_outbox_events (id, tenant_id, owner_id, created_by, event_type, payload) " +
                "VALUES (?, ?, ?, ?, 'TEST', '{}')")) {
            outbox.setObject(1, UUID.randomUUID()); outbox.setObject(2, tenantId);
            outbox.setObject(3, ownerId); outbox.setObject(4, ownerId); outbox.executeUpdate();
        }
        try (PreparedStatement job = connection.prepareStatement(
            "INSERT INTO import_jobs (id, tenant_id, owner_id, created_by, source_csv) VALUES (?, ?, ?, ?, 'name,industry,website,phone')")) {
            job.setObject(1, jobId); job.setObject(2, tenantId); job.setObject(3, ownerId); job.setObject(4, ownerId);
            job.executeUpdate();
        }
    }

    private Connection ownerConnection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private Connection appConnection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), "tenantly_app", "tenantly_app_test");
    }
}
