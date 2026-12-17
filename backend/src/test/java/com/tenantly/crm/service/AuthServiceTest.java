package com.tenantly.crm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.domain.RefreshToken;
import com.tenantly.crm.domain.Role;
import com.tenantly.crm.domain.Tenant;
import com.tenantly.crm.domain.User;
import com.tenantly.crm.repository.RefreshTokenRepository;
import com.tenantly.crm.repository.TenantRepository;
import com.tenantly.crm.repository.UserRepository;
import com.tenantly.crm.security.JwtProperties;
import com.tenantly.crm.security.JwtService;
import com.tenantly.crm.web.dto.AuthResponse;
import com.tenantly.crm.web.dto.LoginRequest;
import com.tenantly.crm.web.dto.RegisterTenantRequest;
import com.tenantly.crm.web.error.ConflictException;
import com.tenantly.crm.web.error.UnauthorizedException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        String secret = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());
        JwtProperties props = new JwtProperties(secret, 900, 3600, "tenantly-test");
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        jwtService = new JwtService(props);
        authService = new AuthService(
            tenantRepository,
            userRepository,
            refreshTokenRepository,
            passwordEncoder,
            jwtService,
            props,
            clock
        );
    }

    @Test
    void registerTenantCreatesAdminAndIssuesTokens() {
        when(tenantRepository.existsBySlugIgnoreCase("acme")).thenReturn(false);
        when(tenantRepository.save(any(Tenant.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = authService.registerTenant(new RegisterTenantRequest(
            "Acme Corp",
            "Acme",
            "Alice Admin",
            "Alice@Acme.io",
            "SuperSecret123",
            PlanTier.PRO
        ));

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.user().tenantSlug()).isEqualTo("acme");
        assertThat(response.user().email()).isEqualTo("alice@acme.io");
        assertThat(response.user().role()).isEqualTo(Role.TENANT_ADMIN);
        assertThat(response.user().planTier()).isEqualTo(PlanTier.PRO);
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void registerTenantRejectsDuplicateSlug() {
        when(tenantRepository.existsBySlugIgnoreCase("acme")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerTenant(new RegisterTenantRequest(
            "Acme Corp",
            "acme",
            "Alice Admin",
            "alice@acme.io",
            "SuperSecret123",
            null
        ))).isInstanceOf(ConflictException.class);
    }

    @Test
    void loginRejectsBadPasswordWithGenericMessage() {
        Tenant tenant = new Tenant(UUID.randomUUID(), "Acme Corp", "acme", PlanTier.FREE);
        User user = new User(
            UUID.randomUUID(),
            tenant,
            "alice@acme.io",
            passwordEncoder.encode("CorrectPassword1"),
            "Alice",
            Role.TENANT_ADMIN
        );
        when(tenantRepository.findBySlugIgnoreCase("acme")).thenReturn(Optional.of(tenant));
        when(userRepository.findByTenantIdAndEmailWithTenant(tenant.getId(), "alice@acme.io"))
            .thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("acme", "alice@acme.io", "WrongPassword")))
            .isInstanceOf(UnauthorizedException.class)
            .hasMessage("Invalid credentials");
    }

    @Test
    void refreshRotatesTokenAndDetectsReuse() {
        Tenant tenant = new Tenant(UUID.randomUUID(), "Acme Corp", "acme", PlanTier.FREE);
        User user = new User(UUID.randomUUID(), tenant, "alice@acme.io", "hash", "Alice", Role.TENANT_ADMIN);
        String rawToken = "raw-refresh-token";
        RefreshToken stored = new RefreshToken(
            UUID.randomUUID(),
            tenant.getId(),
            user,
            jwtService.hashToken(rawToken),
            NOW.plusSeconds(1800)
        );

        when(refreshTokenRepository.findByTokenHashWithUserAndTenant(stored.getTokenHash()))
            .thenReturn(Optional.of(stored));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse rotated = authService.refresh(rawToken);
        assertThat(rotated.refreshToken()).isNotBlank().isNotEqualTo(rawToken);
        assertThat(stored.isRevoked()).isTrue();
        assertThat(stored.getReplacedByTokenId()).isNotNull();

        // Reusing the already-revoked token must trigger full active session revocation.
        assertThatThrownBy(() -> authService.refresh(rawToken))
            .isInstanceOf(UnauthorizedException.class);
        verify(refreshTokenRepository).revokeAllActiveTokensForUser(eq(tenant.getId()), eq(user.getId()), eq(NOW));
    }

    @Test
    void logoutRevokesToken() {
        Tenant tenant = new Tenant(UUID.randomUUID(), "Acme Corp", "acme", PlanTier.FREE);
        User user = new User(UUID.randomUUID(), tenant, "alice@acme.io", "hash", "Alice", Role.TENANT_ADMIN);
        RefreshToken stored = new RefreshToken(
            UUID.randomUUID(),
            tenant.getId(),
            user,
            jwtService.hashToken("token-1"),
            NOW.plusSeconds(1800)
        );
        when(refreshTokenRepository.findByTokenHashWithUserAndTenant(stored.getTokenHash()))
            .thenReturn(Optional.of(stored));

        authService.logout("token-1");
        assertThat(stored.isRevoked()).isTrue();
    }
}
