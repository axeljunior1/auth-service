package com.authservice.domain.model.value;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifiant unique d'un refresh token (claim tokenId dans le JWT).
 */
public final class TokenId {

    private final UUID value;

    public TokenId(UUID value) {
        this.value = Objects.requireNonNull(value, "tokenId");
    }

    public static TokenId of(UUID value) {
        return new TokenId(value);
    }

    public static TokenId generate() {
        return new TokenId(UUID.randomUUID());
    }

    public UUID getValue() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TokenId tokenId = (TokenId) o;
        return value.equals(tokenId.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }
}
