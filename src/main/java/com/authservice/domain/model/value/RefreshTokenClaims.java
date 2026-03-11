package com.authservice.domain.model.value;

import java.util.Objects;

/**
 * Claims extraits d'un refresh token JWT valide (domaine).
 */
public final class RefreshTokenClaims {

    private final UserId userId;
    private final TokenId tokenId;

    public RefreshTokenClaims(UserId userId, TokenId tokenId) {
        this.userId = Objects.requireNonNull(userId, "userId");
        this.tokenId = Objects.requireNonNull(tokenId, "tokenId");
    }

    public UserId getUserId() {
        return userId;
    }

    public TokenId getTokenId() {
        return tokenId;
    }
}
