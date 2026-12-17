package com.tenantly.crm.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.domain.Role;
import com.tenantly.crm.domain.Tenant;
import com.tenantly.crm.domain.User;
import io.jsonwebtoken.JwtException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = Base64.getEncoder()
        .encodeToString("0123456789abcdef0123456789abcdef".getBytes());

    @Test
    void generateAndParseAccessTokenRoundTrip() {
        Instant fixedNow = Instant.parse("2026-01-15T10:00:00Z");
        JwtProperties props = new JwtProperties(SECRET, 900, 3600, "tenantly-test");
        JwtService jwtService = new JwtService(props, Clock.fixed(fixedNow, ZoneOffset.UTC));

        Tenant tenant = new Tenant(UUID.randomUUID(), "Acme Corp", "acme", PlanTier.PRO);
        User user = new User(UUID.randomUUID(), tenant, "admin@acme.io", "hash", "Alice Admin", Role.TENANT_ADMIN);

        String token = jwtService.generateAccessToken(user);
        TenantlyPrincipal principal = jwtService.parseAccessToken(token);

        assertThat(principal.userId()).isEqualTo(user.getId());
        assertThat(principal.tenantId()).isEqualTo(tenant.getId());
        assertThat(principal.tenantSlug()).isEqualTo("acme");
        assertThat(principal.email()).isEqualTo("admin@acme.io");
        assertThat(principal.role()).isEqualTo(Role.TENANT_ADMIN);
        assertThat(principal.planTier()).isEqualTo(PlanTier.PRO);
    }

    @Test
    void parseAccessTokenRejectsExpiredToken() {
        Instant issuedAt = Instant.parse("2026-01-15T10:00:00Z");
        JwtProperties props = new JwtProperties(SECRET, 60, 3600, "tenantly-test");
        JwtService issuerService = new JwtService(props, Clock.fixed(issuedAt, ZoneOffset.UTC));
        JwtService verifierService = new JwtService(props, Clock.fixed(issuedAt.plusSeconds(120), ZoneOffset.UTC));

        Tenant tenant = new Tenant(UUID.randomUUID(), "Acme Corp", "acme", PlanTier.FREE);
        User user = new User(UUID.randomUUID(), tenant, "rep@acme.io", "hash", "Bob Rep", Role.SALES_REP);

        String token = issuerService.generateAccessToken(user);

        assertThatThrownBy(() -> verifierService.parseAccessToken(token))
            .isInstanceOf(JwtException.class);
    }

    @Test
    void parseAccessTokenRejectsTamperedSignature() {
        JwtProperties props = new JwtProperties(SECRET, 900, 3600, "tenantly-test");
        JwtService jwtService = new JwtService(props);

        Tenant tenant = new Tenant(UUID.randomUUID(), "Acme Corp", "acme", PlanTier.FREE);
        User user = new User(UUID.randomUUID(), tenant, "rep@acme.io", "hash", "Bob Rep", Role.SALES_REP);

        String token = jwtService.generateAccessToken(user);
        String tampered = token.substring(0, token.length() - 4) + "AAAA";

        assertThatThrownBy(() -> jwtService.parseAccessToken(tampered))
            .isInstanceOf(JwtException.class);
    }

    @Test
    void hashTokenIsDeterministicSha256Hex() {
        JwtProperties props = new JwtProperties(SECRET, 900, 3600, "tenantly-test");
        JwtService jwtService = new JwtService(props);

        String raw1 = jwtService.generateOpaqueRefreshToken();
        String raw2 = jwtService.generateOpaqueRefreshToken();

        assertThat(raw1).isNotBlank().isNotEqualTo(raw2);
        assertThat(jwtService.hashToken(raw1))
            .hasSize(64)
            .isEqualTo(jwtService.hashToken(raw1))
            .isNotEqualTo(jwtService.hashToken(raw2));
    }
}
