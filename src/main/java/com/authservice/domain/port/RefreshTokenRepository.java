package com.authservice.domain.port;

import com.authservice.domain.model.RefreshToken;
import com.authservice.domain.model.value.TokenId;
import com.authservice.domain.model.value.UserId;

import java.time.Instant;
import java.util.Optional;

/**
 * Port de persistance des refresh tokens (domaine).
 * Révocation par digest (logout) ou globale par utilisateur (détection de compromission).
 */
public interface RefreshTokenRepository {

    Optional<RefreshToken> findByTokenDigest(String digest);

    Optional<RefreshToken> findById(TokenId id);

    RefreshToken save(RefreshToken token);

    /** Révocation d'un token par son digest (rotation ou logout). */
    void revokeByTokenDigest(String digest, Instant revokedAt);

    /** Révocation de tous les refresh tokens d'un utilisateur (en cas de réutilisation suspecte). */
    void revokeAllForUser(UserId userId, Instant revokedAt);

    void deleteExpiredAndRevokedBefore(Instant before);
}
