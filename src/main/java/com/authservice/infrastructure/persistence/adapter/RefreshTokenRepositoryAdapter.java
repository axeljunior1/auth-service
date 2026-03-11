package com.authservice.infrastructure.persistence.adapter;

import com.authservice.domain.model.RefreshToken;
import com.authservice.domain.model.value.TokenId;
import com.authservice.domain.model.value.UserId;
import com.authservice.domain.port.RefreshTokenRepository;
import com.authservice.infrastructure.persistence.entity.RefreshTokenEntity;
import com.authservice.infrastructure.persistence.entity.UserEntity;
import com.authservice.infrastructure.persistence.repository.RefreshTokenJpaRepository;
import com.authservice.infrastructure.persistence.repository.UserJpaRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;

/**
 * Adapteur persistance : port RefreshTokenRepository → JPA.
 */
@Component
public class RefreshTokenRepositoryAdapter implements RefreshTokenRepository {

    private final RefreshTokenJpaRepository jpaRepository;
    private final UserJpaRepository userJpaRepository;

    public RefreshTokenRepositoryAdapter(RefreshTokenJpaRepository jpaRepository, UserJpaRepository userJpaRepository) {
        this.jpaRepository = jpaRepository;
        this.userJpaRepository = userJpaRepository;
    }

    @Override
    public Optional<RefreshToken> findByTokenDigest(String digest) {
        return jpaRepository.findByTokenDigest(digest)
                .map(this::toDomain);
    }

    @Override
    public Optional<RefreshToken> findById(TokenId id) {
        return jpaRepository.findById(id.getValue())
                .map(this::toDomain);
    }

    @Override
    public RefreshToken save(RefreshToken token) {
        RefreshTokenEntity entity = toEntity(token);
        RefreshTokenEntity saved = jpaRepository.save(entity);
        return toDomain(saved);
    }

    @Override
    public void revokeByTokenDigest(String digest, Instant revokedAt) {
        jpaRepository.revokeByTokenDigest(digest, revokedAt != null ? revokedAt : Instant.now());
    }

    @Override
    public void revokeAllForUser(UserId userId, Instant revokedAt) {
        Instant at = revokedAt != null ? revokedAt : Instant.now();
        jpaRepository.revokeAllForUser(userId.getValue(), at);
    }

    @Override
    public void deleteExpiredAndRevokedBefore(Instant before) {
        jpaRepository.deleteExpiredAndRevokedBefore(before);
    }

    private RefreshToken toDomain(RefreshTokenEntity e) {
        return new RefreshToken(
                TokenId.of(e.getId()),
                e.getTokenDigest(),
                UserId.of(e.getUser().getId()),
                e.getExpiresAt(),
                e.isRevoked(),
                e.getCreatedAt()
        );
    }

    private RefreshTokenEntity toEntity(RefreshToken t) {
        UserEntity user = userJpaRepository.findById(t.getUserId().getValue())
                .orElseThrow(() -> new IllegalStateException("User not found for refresh token"));
        RefreshTokenEntity e = new RefreshTokenEntity();
        e.setId(t.getId().getValue());
        e.setTokenDigest(t.getTokenDigest());
        e.setUser(user);
        e.setExpiresAt(t.getExpiresAt());
        e.setRevoked(t.isRevoked());
        e.setCreatedAt(t.getCreatedAt());
        return e;
    }
}
