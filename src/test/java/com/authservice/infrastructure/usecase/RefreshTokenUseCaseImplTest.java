package com.authservice.infrastructure.usecase;

import com.authservice.application.dto.request.RefreshRequest;
import com.authservice.application.dto.response.TokenResponse;
import com.authservice.application.exception.TokenExpiredException;
import com.authservice.application.exception.TokenRevokedException;
import com.authservice.domain.model.Permission;
import com.authservice.domain.model.RefreshToken;
import com.authservice.domain.model.Role;
import com.authservice.domain.model.User;
import com.authservice.domain.model.value.RefreshTokenClaims;
import com.authservice.domain.model.value.TokenId;
import com.authservice.domain.model.value.UserId;
import com.authservice.domain.model.value.Username;
import com.authservice.domain.port.RefreshTokenRepository;
import com.authservice.domain.port.TokenProvider;
import com.authservice.domain.port.UserRepository;
import com.authservice.application.exception.InvalidTokenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests du cas d'usage refresh : rotation, token invalide/expiré/révoqué, réutilisation.
 */
@ExtendWith(MockitoExtension.class)
class RefreshTokenUseCaseImplTest {

    private static final UserId USER_ID = UserId.of(UUID.randomUUID());
    private static final TokenId TOKEN_ID = TokenId.generate();
    private static final Role ROLE_USER = new Role(1L, "USER", Set.of(new Permission(1L, "user:read")));
    private static final String DIGEST = "a".repeat(64);

    @Mock
    private TokenProvider tokenProvider;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private UserRepository userRepository;

    private RefreshTokenUseCaseImpl refreshTokenUseCase;
    private User enabledUser;
    private RefreshToken storedTokenNotRevoked;

    @BeforeEach
    void setUp() {
        refreshTokenUseCase = new RefreshTokenUseCaseImpl(tokenProvider, refreshTokenRepository, userRepository);
        enabledUser = new User(
                USER_ID,
                Username.of("alice"),
                "hash",
                null,
                true,
                Set.of(ROLE_USER),
                Instant.now(),
                Instant.now(),
                null,
                0,
                null
        );
        storedTokenNotRevoked = new RefreshToken(
                TOKEN_ID,
                DIGEST,
                USER_ID,
                Instant.now().plusSeconds(3600),
                false,
                Instant.now()
        );
    }

    @Test
    void execute_success_rotatesTokenAndReturnsNewPair() {
        RefreshRequest request = new RefreshRequest();
        request.setRefreshToken("valid-refresh-token");

        RefreshTokenClaims claims = new RefreshTokenClaims(USER_ID, TOKEN_ID);
        when(tokenProvider.validateRefreshToken("valid-refresh-token")).thenReturn(Optional.of(claims));
        when(refreshTokenRepository.findByTokenDigest(any())).thenReturn(Optional.of(storedTokenNotRevoked));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(enabledUser));
        when(tokenProvider.generateAccessToken(any(), eq("alice"), any(), any())).thenReturn("newAccess");
        when(tokenProvider.generateRefreshToken(any(), any())).thenReturn("newRefresh");
        when(tokenProvider.getAccessTokenValiditySeconds()).thenReturn(900L);
        when(tokenProvider.getRefreshTokenValiditySeconds()).thenReturn(604800L);

        TokenResponse response = refreshTokenUseCase.execute(request);

        assertThat(response.getAccessToken()).isEqualTo("newAccess");
        assertThat(response.getRefreshToken()).isEqualTo("newRefresh");
        verify(refreshTokenRepository).revokeByTokenDigest(any(), any(Instant.class));
        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getValue().isRevoked()).isFalse();
    }

    @Test
    void execute_invalidToken_throwsInvalidTokenException() {
        RefreshRequest request = new RefreshRequest();
        request.setRefreshToken("invalid");

        when(tokenProvider.validateRefreshToken("invalid")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> refreshTokenUseCase.execute(request))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void execute_tokenNotInStore_throwsTokenRevokedException() {
        RefreshRequest request = new RefreshRequest();
        request.setRefreshToken("valid-token");
        RefreshTokenClaims claims = new RefreshTokenClaims(USER_ID, TOKEN_ID);
        when(tokenProvider.validateRefreshToken("valid-token")).thenReturn(Optional.of(claims));
        when(refreshTokenRepository.findByTokenDigest(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> refreshTokenUseCase.execute(request))
                .isInstanceOf(TokenRevokedException.class);
    }

    @Test
    void execute_tokenAlreadyRevoked_revokesAllForUserAndThrowsTokenRevokedException() {
        RefreshRequest request = new RefreshRequest();
        request.setRefreshToken("reused-token");
        RefreshTokenClaims claims = new RefreshTokenClaims(USER_ID, TOKEN_ID);
        RefreshToken revokedToken = new RefreshToken(TOKEN_ID, DIGEST, USER_ID, Instant.now().plusSeconds(3600), true, Instant.now());

        when(tokenProvider.validateRefreshToken("reused-token")).thenReturn(Optional.of(claims));
        when(refreshTokenRepository.findByTokenDigest(any())).thenReturn(Optional.of(revokedToken));

        assertThatThrownBy(() -> refreshTokenUseCase.execute(request))
                .isInstanceOf(TokenRevokedException.class);
        verify(refreshTokenRepository).revokeAllForUser(eq(USER_ID), any(Instant.class));
    }

    @Test
    void execute_tokenExpired_throwsTokenExpiredException() {
        RefreshRequest request = new RefreshRequest();
        request.setRefreshToken("valid-token");
        RefreshTokenClaims claims = new RefreshTokenClaims(USER_ID, TOKEN_ID);
        RefreshToken expiredToken = new RefreshToken(TOKEN_ID, DIGEST, USER_ID, Instant.now().minusSeconds(1), false, Instant.now());

        when(tokenProvider.validateRefreshToken("valid-token")).thenReturn(Optional.of(claims));
        when(refreshTokenRepository.findByTokenDigest(any())).thenReturn(Optional.of(expiredToken));

        assertThatThrownBy(() -> refreshTokenUseCase.execute(request))
                .isInstanceOf(TokenExpiredException.class);
    }

    @Test
    void execute_userDisabled_throwsTokenRevokedException() {
        User disabledUser = new User(USER_ID, Username.of("alice"), "hash", null, false, Set.of(ROLE_USER),
                Instant.now(), Instant.now(), null, 0, null);
        RefreshRequest request = new RefreshRequest();
        request.setRefreshToken("valid-token");
        RefreshTokenClaims claims = new RefreshTokenClaims(USER_ID, TOKEN_ID);
        when(tokenProvider.validateRefreshToken("valid-token")).thenReturn(Optional.of(claims));
        when(refreshTokenRepository.findByTokenDigest(any())).thenReturn(Optional.of(storedTokenNotRevoked));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(disabledUser));

        assertThatThrownBy(() -> refreshTokenUseCase.execute(request))
                .isInstanceOf(TokenRevokedException.class);
    }
}
