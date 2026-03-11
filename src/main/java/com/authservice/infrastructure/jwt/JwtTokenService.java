package com.authservice.infrastructure.jwt;

import com.authservice.domain.model.value.AccessTokenClaims;
import com.authservice.domain.model.value.RefreshTokenClaims;
import com.authservice.domain.model.value.TokenId;
import com.authservice.domain.model.value.UserId;
import com.authservice.domain.port.TokenProvider;
import com.authservice.infrastructure.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implémentation HMAC (HS256) du port TokenProvider.
 * Génération et validation des access/refresh tokens ; secret et durées issus de la configuration.
 */
@Service
public class JwtTokenService implements TokenProvider {

    private static final int HMAC_MIN_KEY_BYTES = 32;

    private final JwtProperties properties;
    private final SecretKey secretKey;

    public JwtTokenService(JwtProperties properties) {
        this.properties = properties;
        byte[] secretBytes = properties.getSecret().getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < HMAC_MIN_KEY_BYTES) {
            throw new IllegalStateException(
                    "JWT secret must be at least " + HMAC_MIN_KEY_BYTES + " bytes for HS256. " +
                    "Set JWT_SECRET with a longer value.");
        }
        this.secretKey = Keys.hmacShaKeyFor(secretBytes);
    }

    @Override
    public String generateAccessToken(UserId userId, String username, Set<String> roles, Set<String> permissions) {
        Instant now = Instant.now();
        Instant exp = now.plusSeconds(properties.getAccessTokenValiditySeconds());
        List<String> permissionList = permissions == null ? List.of() : permissions.stream().sorted().toList();
        return Jwts.builder()
                .subject(userId.getValue().toString())
                .claim(JwtClaimNames.USERNAME, username)
                .claim(JwtClaimNames.PERMISSIONS, permissionList)
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(secretKey)
                .compact();
    }

    @Override
    public String generateRefreshToken(UserId userId, TokenId tokenId) {
        Instant now = Instant.now();
        Instant exp = now.plusSeconds(properties.getRefreshTokenValiditySeconds());
        return Jwts.builder()
                .subject(userId.getValue().toString())
                .claim(JwtClaimNames.TOKEN_ID, tokenId.getValue().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(secretKey)
                .compact();
    }

    @Override
    public Optional<AccessTokenClaims> validateAccessToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            UserId userId = UserId.of(UUID.fromString(claims.getSubject()));
            String username = claims.get(JwtClaimNames.USERNAME, String.class);
            @SuppressWarnings("unchecked")
            List<String> authorities = claims.get(JwtClaimNames.PERMISSIONS, List.class);
            if (authorities == null) authorities = List.of();
            return Optional.of(new AccessTokenClaims(userId, username, authorities));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<RefreshTokenClaims> validateRefreshToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            UserId userId = UserId.of(UUID.fromString(claims.getSubject()));
            String tokenIdStr = claims.get(JwtClaimNames.TOKEN_ID, String.class);
            if (tokenIdStr == null) return Optional.empty();
            TokenId tokenId = TokenId.of(UUID.fromString(tokenIdStr));
            return Optional.of(new RefreshTokenClaims(userId, tokenId));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    @Override
    public long getAccessTokenValiditySeconds() {
        return properties.getAccessTokenValiditySeconds();
    }

    @Override
    public long getRefreshTokenValiditySeconds() {
        return properties.getRefreshTokenValiditySeconds();
    }

    /** Noms des claims JWT (éviter les chaînes en dur, cohérence validation/génération). */
    public static final class JwtClaimNames {
        public static final String USERNAME = "username";
        public static final String PERMISSIONS = "permissions";
        public static final String TOKEN_ID = "tokenId";
        private JwtClaimNames() {}
    }
}
