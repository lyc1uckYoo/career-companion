package com.careercompanion.framework.auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public class JwtTokenService {

    private static final int MINIMUM_SECRET_BYTES = 32;

    private final byte[] secret;
    private final long ttlSeconds;
    private final String issuer;
    private final Clock clock;

    public JwtTokenService(JwtProperties properties) {
        this(properties, Clock.systemUTC());
    }

    public JwtTokenService(JwtProperties properties, Clock clock) {
        if (properties.secret() == null
                || properties.secret().getBytes(StandardCharsets.UTF_8).length < MINIMUM_SECRET_BYTES) {
            throw new IllegalArgumentException("JWT secret must contain at least 32 UTF-8 bytes");
        }
        if (properties.ttlSeconds() <= 0) {
            throw new IllegalArgumentException("JWT TTL must be greater than zero");
        }
        if (properties.issuer() == null || properties.issuer().isBlank()) {
            throw new IllegalArgumentException("JWT issuer must not be blank");
        }
        this.secret = properties.secret().getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = properties.ttlSeconds();
        this.issuer = properties.issuer();
        this.clock = clock;
    }

    public String issue(AuthenticatedPrincipal principal) {
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plusSeconds(ttlSeconds);
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(Long.toString(principal.principalId()))
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .claim("principalId", principal.principalId())
                .claim("principalType", principal.principalType().name())
                .claim("username", principal.username())
                .claim("roles", principal.roles())
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        try {
            jwt.sign(new MACSigner(secret));
            return jwt.serialize();
        } catch (JOSEException exception) {
            throw new JwtTokenException("Unable to sign JWT", exception);
        }
    }

    public AuthenticatedPrincipal parse(String token) {
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())
                    || !jwt.verify(new MACVerifier(secret))) {
                throw new JwtTokenException("JWT signature is invalid");
            }
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            validateRegisteredClaims(claims);
            long principalId = claims.getLongClaim("principalId");
            String principalType = claims.getStringClaim("principalType");
            String username = claims.getStringClaim("username");
            if (principalId <= 0
                    || !Long.toString(principalId).equals(claims.getSubject())
                    || username == null
                    || username.isBlank()) {
                throw new JwtTokenException("JWT principal claims are invalid");
            }
            return new AuthenticatedPrincipal(
                    principalId,
                    PrincipalType.valueOf(principalType),
                    username,
                    requiredRoles(claims)
            );
        } catch (ParseException | JOSEException | IllegalArgumentException | NullPointerException exception) {
            throw new JwtTokenException("JWT is invalid", exception);
        }
    }

    public long ttlSeconds() {
        return ttlSeconds;
    }

    private void validateRegisteredClaims(JWTClaimsSet claims) {
        if (!issuer.equals(claims.getIssuer())) {
            throw new JwtTokenException("JWT issuer is invalid");
        }
        if (claims.getIssueTime() == null || claims.getExpirationTime() == null || claims.getJWTID() == null) {
            throw new JwtTokenException("JWT registered claims are incomplete");
        }
        if (!claims.getExpirationTime().toInstant().isAfter(clock.instant())) {
            throw new JwtTokenException("JWT has expired");
        }
        if (claims.getIssueTime().toInstant().isAfter(clock.instant().plusSeconds(30))) {
            throw new JwtTokenException("JWT issue time is invalid");
        }
    }

    private List<String> requiredRoles(JWTClaimsSet claims) throws ParseException {
        List<String> roles = claims.getStringListClaim("roles");
        if (roles == null || roles.isEmpty() || roles.stream().anyMatch(role -> role == null || role.isBlank())) {
            throw new JwtTokenException("JWT roles are invalid");
        }
        return roles;
    }
}
