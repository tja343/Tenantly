package com.tenantly.crm.security;

import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.domain.Role;
import com.tenantly.crm.domain.Tenant;
import com.tenantly.crm.domain.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Issues and verifies stateless HMAC-SHA256 JWT access tokens and opaque refresh tokens.
 * Access tokens carry tenant_id ("tid") and plan tier ("tier") claims so downstream filters
 * can bind {@link com.tenantly.crm.tenancy.TenantContext} without a database round-trip.
 */
@Service
public class JwtService {

    public static final String CLAIM_TENANT_ID = "tid";
    public static final String CLAIM_TENANT_SLUG = "tslug";
    public static final String CLAIM_EMAIL = "email";
    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_PLAN_TIER = "tier";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final JwtProperties properties;
    private final SecretKey signingKey;
    private final Clock clock;

    @Autowired
    public JwtService(JwtProperties properties) {
        this(properties, Clock.systemUTC());
    }

    JwtService(JwtProperties properties, Clock clock) {
        this.properties = properties;
        byte[] keyBytes = Decoders.BASE64.decode(properties.secret());
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("JWT secret must decode to at least 256 bits (32 bytes)");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.clock = clock;
    }

    public String generateAccessToken(User user) {
        Tenant tenant = user.getTenant();
        Instant now = clock.instant();
        Instant exp = now.plusSeconds(properties.accessTokenExpirationSeconds());

        return Jwts.builder()
            .issuer(properties.issuer())
            .subject(user.getId().toString())
            .claim(CLAIM_TENANT_ID, tenant.getId().toString())
            .claim(CLAIM_TENANT_SLUG, tenant.getSlug())
            .claim(CLAIM_EMAIL, user.getEmail())
            .claim(CLAIM_ROLE, user.getRole().name())
            .claim(CLAIM_PLAN_TIER, tenant.getPlanTier().name())
            .issuedAt(Date.from(now))
            .expiration(Date.from(exp))
            .signWith(signingKey, Jwts.SIG.HS256)
            .compact();
    }

    public TenantlyPrincipal parseAccessToken(String token) {
        Claims claims = Jwts.parser()
            .verifyWith(signingKey)
            .requireIssuer(properties.issuer())
            .clock(() -> Date.from(clock.instant()))
            .build()
            .parseSignedClaims(token)
            .getPayload();

        try {
            UUID userId = UUID.fromString(claims.getSubject());
            UUID tenantId = UUID.fromString(claims.get(CLAIM_TENANT_ID, String.class));
            String tenantSlug = claims.get(CLAIM_TENANT_SLUG, String.class);
            String email = claims.get(CLAIM_EMAIL, String.class);
            Role role = Role.valueOf(claims.get(CLAIM_ROLE, String.class));
            PlanTier planTier = PlanTier.valueOf(claims.get(CLAIM_PLAN_TIER, String.class));

            if (tenantSlug == null || email == null) {
                throw new JwtException("Missing required identity claims in token");
            }
            return new TenantlyPrincipal(userId, tenantId, tenantSlug, email, role, planTier);
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new JwtException("Malformed identity claims in token", ex);
        }
    }

    public String generateOpaqueRefreshToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }
}
