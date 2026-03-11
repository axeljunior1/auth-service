package com.authservice.infrastructure.usecase;

import com.authservice.application.dto.request.LoginRequest;
import com.authservice.application.dto.response.TokenResponse;
import com.authservice.application.exception.AccountLockedException;
import com.authservice.application.exception.InvalidCredentialsException;
import com.authservice.application.exception.UserDisabledException;
import com.authservice.domain.model.Permission;
import com.authservice.domain.model.Role;
import com.authservice.domain.model.User;
import com.authservice.domain.model.value.UserId;
import com.authservice.domain.model.value.Username;
import com.authservice.domain.port.PasswordEncoderPort;
import com.authservice.domain.port.RefreshTokenRepository;
import com.authservice.domain.port.TokenProvider;
import com.authservice.domain.port.UserRepository;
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
 * Tests du cas d'usage login : succès, mauvais mot de passe, compte désactivé, compte verrouillé.
 */
@ExtendWith(MockitoExtension.class)
class LoginUseCaseImplTest {

    private static final String PASSWORD_HASH = "$2a$10$dummy";
    private static final UserId USER_ID = UserId.of(UUID.randomUUID());
    private static final Role ROLE_USER = new Role(1L, "USER", Set.of(new Permission(1L, "user:read")));

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoderPort passwordEncoder;
    @Mock
    private TokenProvider tokenProvider;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private LoginUseCaseImpl loginUseCase;
    private User enabledUser;

    @BeforeEach
    void setUp() {
        loginUseCase = new LoginUseCaseImpl(userRepository, passwordEncoder, tokenProvider, refreshTokenRepository);
        enabledUser = new User(
                USER_ID,
                Username.of("alice"),
                PASSWORD_HASH,
                "alice@example.com",
                true,
                Set.of(ROLE_USER),
                Instant.now(),
                Instant.now(),
                null,
                0,
                null
        );
    }

    @Test
    void execute_success_returnsTokensAndSavesRefreshToken() {
        LoginRequest request = new LoginRequest();
        request.setUsername("alice");
        request.setPassword("goodPassword");

        when(userRepository.findByUsername(Username.of("alice"))).thenReturn(Optional.of(enabledUser));
        when(passwordEncoder.matches("goodPassword", PASSWORD_HASH)).thenReturn(true);
        when(tokenProvider.generateAccessToken(any(), eq("alice"), any(), any())).thenReturn("access");
        when(tokenProvider.generateRefreshToken(any(), any())).thenReturn("refresh");
        when(tokenProvider.getAccessTokenValiditySeconds()).thenReturn(900L);
        when(tokenProvider.getRefreshTokenValiditySeconds()).thenReturn(604800L);

        TokenResponse response = loginUseCase.execute(request);

        assertThat(response.getAccessToken()).isEqualTo("access");
        assertThat(response.getRefreshToken()).isEqualTo("refresh");
        assertThat(response.getExpiresIn()).isEqualTo(900L);
        assertThat(response.getTokenType()).isEqualTo("Bearer");

        ArgumentCaptor<com.authservice.domain.model.RefreshToken> saved = ArgumentCaptor.forClass(com.authservice.domain.model.RefreshToken.class);
        verify(refreshTokenRepository).save(saved.capture());
        assertThat(saved.getValue().getTokenDigest()).isNotEmpty();
        assertThat(saved.getValue().getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getValue().isRevoked()).isFalse();
    }

    @Test
    void execute_userNotFound_throwsInvalidCredentials() {
        LoginRequest request = new LoginRequest();
        request.setUsername("unknown");
        request.setPassword("any");

        when(userRepository.findByUsername(Username.of("unknown"))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> loginUseCase.execute(request))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void execute_wrongPassword_throwsInvalidCredentials() {
        LoginRequest request = new LoginRequest();
        request.setUsername("alice");
        request.setPassword("wrongPassword");

        when(userRepository.findByUsername(Username.of("alice"))).thenReturn(Optional.of(enabledUser));
        when(passwordEncoder.matches("wrongPassword", PASSWORD_HASH)).thenReturn(false);

        assertThatThrownBy(() -> loginUseCase.execute(request))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void execute_userDisabled_throwsUserDisabled() {
        User disabledUser = new User(
                USER_ID,
                Username.of("alice"),
                PASSWORD_HASH,
                null,
                false,
                Set.of(ROLE_USER),
                Instant.now(),
                Instant.now(),
                null,
                0,
                null
        );
        LoginRequest request = new LoginRequest();
        request.setUsername("alice");
        request.setPassword("goodPassword");

        when(userRepository.findByUsername(Username.of("alice"))).thenReturn(Optional.of(disabledUser));
        when(passwordEncoder.matches("goodPassword", PASSWORD_HASH)).thenReturn(true);

        assertThatThrownBy(() -> loginUseCase.execute(request))
                .isInstanceOf(UserDisabledException.class);
    }

    @Test
    void execute_accountLocked_throwsAccountLocked() {
        User lockedUser = new User(
                USER_ID,
                Username.of("alice"),
                PASSWORD_HASH,
                null,
                true,
                Set.of(ROLE_USER),
                Instant.now(),
                Instant.now(),
                null,
                3,
                Instant.now().plusSeconds(3600)
        );
        LoginRequest request = new LoginRequest();
        request.setUsername("alice");
        request.setPassword("goodPassword");

        when(userRepository.findByUsername(Username.of("alice"))).thenReturn(Optional.of(lockedUser));
        when(passwordEncoder.matches("goodPassword", PASSWORD_HASH)).thenReturn(true);

        assertThatThrownBy(() -> loginUseCase.execute(request))
                .isInstanceOf(AccountLockedException.class);
    }
}
