package com.authservice.infrastructure.usecase;

import com.authservice.application.dto.request.RefreshRequest;
import com.authservice.application.dto.response.TokenResponse;
import com.authservice.application.exception.InvalidTokenException;
import com.authservice.application.exception.TokenExpiredException;
import com.authservice.application.exception.TokenRevokedException;
import com.authservice.application.usecase.RefreshTokenUseCase;
import com.authservice.domain.model.Permission;
import com.authservice.domain.model.RefreshToken;
import com.authservice.domain.model.User;
import com.authservice.domain.model.value.RefreshTokenClaims;
import com.authservice.domain.model.value.TokenId;
import com.authservice.domain.port.RefreshTokenRepository;
import com.authservice.domain.port.TokenProvider;
import com.authservice.domain.port.UserRepository;
import com.authservice.infrastructure.util.TokenDigestUtil;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Rotation du refresh token : validation (signature, expiration, non révoqué), révocation de l'ancien,
 * émission d'un nouveau couple access + refresh.
 */
@Service
public class RefreshTokenUseCaseImpl implements RefreshTokenUseCase {

    private final TokenProvider tokenProvider;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;

    public RefreshTokenUseCaseImpl(TokenProvider tokenProvider, RefreshTokenRepository refreshTokenRepository, UserRepository userRepository) {
        this.tokenProvider = tokenProvider;
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
    }

    @Override
    public TokenResponse execute(RefreshRequest request) {
        String rawToken = request.getRefreshToken().trim();
        RefreshTokenClaims claims = tokenProvider.validateRefreshToken(rawToken)
                .orElseThrow(InvalidTokenException::new);

        String digest = TokenDigestUtil.sha256Hex(rawToken);
        RefreshToken stored = refreshTokenRepository.findByTokenDigest(digest)
                .orElseThrow(TokenRevokedException::new);

        Instant now = Instant.now();
        if (stored.isRevoked()) {
            refreshTokenRepository.revokeAllForUser(claims.getUserId(), now);
            throw new TokenRevokedException();
        }
        if (stored.getExpiresAt().isBefore(now)) {
            throw new TokenExpiredException();
        }

        refreshTokenRepository.revokeByTokenDigest(digest, now);

        User user = userRepository.findById(claims.getUserId())
                .orElseThrow(TokenRevokedException::new);
        if (!user.isEnabled()) {
            throw new TokenRevokedException();
        }

        TokenId newTokenId = TokenId.generate();
        Set<String> permissions = user.getRoles().stream()
                .flatMap(r -> r.getPermissions().stream())
                .map(Permission::getName)
                .collect(Collectors.toSet());

        String newAccessToken = tokenProvider.generateAccessToken(
                user.getId(),
                user.getUsername().getValue(),
                user.getRoles().stream().map(r -> r.getName()).collect(Collectors.toSet()),
                permissions
        );
        String newRefreshToken = tokenProvider.generateRefreshToken(user.getId(), newTokenId);

        RefreshToken newStored = new RefreshToken(
                newTokenId,
                TokenDigestUtil.sha256Hex(newRefreshToken),
                user.getId(),
                now.plusSeconds(tokenProvider.getRefreshTokenValiditySeconds()),
                false,
                now
        );
        refreshTokenRepository.save(newStored);

        return new TokenResponse(newAccessToken, newRefreshToken, tokenProvider.getAccessTokenValiditySeconds());
    }
}
