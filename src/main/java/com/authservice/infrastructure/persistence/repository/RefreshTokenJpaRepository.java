package com.authservice.infrastructure.persistence.repository;

import com.authservice.infrastructure.persistence.entity.RefreshTokenEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenJpaRepository extends JpaRepository<RefreshTokenEntity, UUID> {

    Optional<RefreshTokenEntity> findByTokenDigest(String tokenDigest);

    @Modifying
    @Query("UPDATE RefreshTokenEntity r SET r.revoked = true, r.revokedAt = :revokedAt WHERE r.tokenDigest = :digest")
    void revokeByTokenDigest(@Param("digest") String digest, @Param("revokedAt") Instant revokedAt);

    @Modifying
    @Query("UPDATE RefreshTokenEntity r SET r.revoked = true, r.revokedAt = :revokedAt WHERE r.user.id = :userId")
    void revokeAllForUser(@Param("userId") UUID userId, @Param("revokedAt") Instant revokedAt);

    @Modifying
    @Query("DELETE FROM RefreshTokenEntity r WHERE (r.revoked = true OR r.expiresAt < :before) AND r.createdAt < :before")
    void deleteExpiredAndRevokedBefore(Instant before);
}
