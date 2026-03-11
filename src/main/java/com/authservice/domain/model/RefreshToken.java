package com.authservice.domain.model;

import com.authservice.domain.model.value.TokenId;
import com.authservice.domain.model.value.UserId;

import java.time.Instant;
import java.util.Objects;

/**
 * Refresh token métier (domaine) : digest stocké, pas le token en clair.
 */
public class RefreshToken {

    private final TokenId id;
    private final String tokenDigest;
    private final UserId userId;
    private final Instant expiresAt;
    private final boolean revoked;
    private final Instant createdAt;

    public RefreshToken(TokenId id, String tokenDigest, UserId userId,
                        Instant expiresAt, boolean revoked, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.tokenDigest = Objects.requireNonNull(tokenDigest, "tokenDigest");
        this.userId = Objects.requireNonNull(userId, "userId");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        this.revoked = revoked;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    public TokenId getId() {
        return id;
    }

    public String getTokenDigest() {
        return tokenDigest;
    }

    public UserId getUserId() {
        return userId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isRevoked() {
        return revoked;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
