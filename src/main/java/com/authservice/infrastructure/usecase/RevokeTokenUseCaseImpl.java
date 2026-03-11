package com.authservice.infrastructure.usecase;

import com.authservice.application.dto.request.RevokeRequest;
import com.authservice.application.dto.response.MessageResponse;
import com.authservice.application.usecase.RevokeTokenUseCase;
import com.authservice.domain.port.RefreshTokenRepository;
import com.authservice.infrastructure.util.TokenDigestUtil;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Révocation d'un refresh token par digest. Idempotent (déjà révoqué ou inconnu → succès).
 */
@Service
public class RevokeTokenUseCaseImpl implements RevokeTokenUseCase {

    private final RefreshTokenRepository refreshTokenRepository;

    public RevokeTokenUseCaseImpl(RefreshTokenRepository refreshTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Override
    public MessageResponse execute(RevokeRequest request) {
        String rawToken = request.getRefreshToken() != null ? request.getRefreshToken().trim() : "";
        if (rawToken.isEmpty()) {
            return new MessageResponse("Token revoked");
        }
        String digest = TokenDigestUtil.sha256Hex(rawToken);
        refreshTokenRepository.revokeByTokenDigest(digest, Instant.now());
        return new MessageResponse("Token revoked");
    }
}
