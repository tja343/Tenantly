package com.tenantly.crm.service;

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
import com.tenantly.crm.web.dto.UserResponse;
import com.tenantly.crm.web.error.ConflictException;
import com.tenantly.crm.web.error.UnauthorizedException;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String INVALID_CREDENTIALS = "Invalid credentials";

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final Clock clock;

    @Autowired
    public AuthService(
        TenantRepository tenantRepository,
        UserRepository userRepository,
        RefreshTokenRepository refreshTokenRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        JwtProperties jwtProperties
    ) {
        this(
            tenantRepository,
            userRepository,
            refreshTokenRepository,
            passwordEncoder,
            jwtService,
            jwtProperties,
            Clock.systemUTC()
        );
    }

    AuthService(
        TenantRepository tenantRepository,
        UserRepository userRepository,
        RefreshTokenRepository refreshTokenRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        JwtProperties jwtProperties,
        Clock clock
    ) {
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.clock = clock;
    }

    @Transactional
    public AuthResponse registerTenant(RegisterTenantRequest request) {
        String normalizedSlug = request.tenantSlug().trim().toLowerCase(Locale.ROOT);
        String normalizedEmail = request.adminEmail().trim().toLowerCase(Locale.ROOT);

        if (tenantRepository.existsBySlugIgnoreCase(normalizedSlug)) {
            throw new ConflictException("Tenant slug is already taken: " + normalizedSlug);
        }

        PlanTier tier = request.planTier() != null ? request.planTier() : PlanTier.FREE;
        Tenant tenant = tenantRepository.save(new Tenant(
            UUID.randomUUID(),
            request.tenantName().trim(),
            normalizedSlug,
            tier
        ));

        User admin = userRepository.save(new User(
            UUID.randomUUID(),
            tenant,
            normalizedEmail,
            passwordEncoder.encode(request.password()),
            request.adminFullName().trim(),
            Role.TENANT_ADMIN
        ));

        log.info("Registered tenant slug={} id={} tier={}", tenant.getSlug(), tenant.getId(), tenant.getPlanTier());
        return issueTokenPair(admin);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedSlug = request.tenantSlug().trim().toLowerCase(Locale.ROOT);
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        Tenant tenant = tenantRepository.findBySlugIgnoreCase(normalizedSlug)
            .filter(Tenant::isActive)
            .orElseThrow(() -> new UnauthorizedException(INVALID_CREDENTIALS));

        User user = userRepository.findByTenantIdAndEmailWithTenant(tenant.getId(), normalizedEmail)
            .filter(User::isActive)
            .orElseThrow(() -> new UnauthorizedException(INVALID_CREDENTIALS));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException(INVALID_CREDENTIALS);
        }

        return issueTokenPair(user);
    }

    // Never roll back security revocations (reuse detection / expired token cleanup)
    // when throwing UnauthorizedException.
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse refresh(String rawRefreshToken) {
        String tokenHash = jwtService.hashToken(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHashWithUserAndTenant(tokenHash)
            .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        Instant now = clock.instant();
        User user = existing.getUser();

        // Reuse detection: if an already-rotated token is presented again, revoke all
        // active tokens for this user in the tenant to contain potential token theft.
        if (existing.isRevoked()) {
            log.warn("Refresh token reuse detected for userId={} tenantId={}; revoking active sessions",
                user.getId(), existing.getTenantId());
            refreshTokenRepository.revokeAllActiveTokensForUser(existing.getTenantId(), user.getId(), now);
            throw new UnauthorizedException("Refresh token has already been used or revoked");
        }

        if (existing.isExpired(now) || !user.isActive() || !user.getTenant().isActive()) {
            existing.revoke(now, null);
            throw new UnauthorizedException("Refresh token expired or account inactive");
        }

        String newRawRefreshToken = jwtService.generateOpaqueRefreshToken();
        RefreshToken replacement = new RefreshToken(
            UUID.randomUUID(),
            existing.getTenantId(),
            user,
            jwtService.hashToken(newRawRefreshToken),
            now.plusSeconds(jwtProperties.refreshTokenExpirationSeconds())
        );
        refreshTokenRepository.save(replacement);
        existing.revoke(now, replacement.getId());

        String accessToken = jwtService.generateAccessToken(user);
        return new AuthResponse(
            accessToken,
            newRawRefreshToken,
            "Bearer",
            jwtProperties.accessTokenExpirationSeconds(),
            UserResponse.from(user)
        );
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        String tokenHash = jwtService.hashToken(rawRefreshToken);
        refreshTokenRepository.findByTokenHashWithUserAndTenant(tokenHash).ifPresent(token -> {
            if (!token.isRevoked()) {
                token.revoke(clock.instant(), null);
            }
        });
    }

    private AuthResponse issueTokenPair(User user) {
        Instant now = clock.instant();
        String accessToken = jwtService.generateAccessToken(user);
        String rawRefreshToken = jwtService.generateOpaqueRefreshToken();

        RefreshToken refreshToken = new RefreshToken(
            UUID.randomUUID(),
            user.getTenantId(),
            user,
            jwtService.hashToken(rawRefreshToken),
            now.plusSeconds(jwtProperties.refreshTokenExpirationSeconds())
        );
        refreshTokenRepository.save(refreshToken);

        return new AuthResponse(
            accessToken,
            rawRefreshToken,
            "Bearer",
            jwtProperties.accessTokenExpirationSeconds(),
            UserResponse.from(user)
        );
    }
}
