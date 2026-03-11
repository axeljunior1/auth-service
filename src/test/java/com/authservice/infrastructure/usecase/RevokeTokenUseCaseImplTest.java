package com.authservice.infrastructure.usecase;

import com.authservice.application.dto.request.RevokeRequest;
import com.authservice.application.dto.response.MessageResponse;
import com.authservice.domain.port.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Tests du cas d'usage revoke : succès, idempotence (token vide ou inconnu).
 */
@ExtendWith(MockitoExtension.class)
class RevokeTokenUseCaseImplTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Test
    void execute_withToken_callsRevokeAndReturnsMessage() {
        RevokeTokenUseCaseImpl revokeUseCase = new RevokeTokenUseCaseImpl(refreshTokenRepository);
        RevokeRequest request = new RevokeRequest();
        request.setRefreshToken("some-refresh-token");

        MessageResponse response = revokeUseCase.execute(request);

        assertThat(response.getMessage()).isEqualTo("Token revoked");
        verify(refreshTokenRepository).revokeByTokenDigest(any(), any(java.time.Instant.class));
    }

    @Test
    void execute_withNullRefreshToken_returnsSuccessWithoutCallingRevoke() {
        RevokeTokenUseCaseImpl revokeUseCase = new RevokeTokenUseCaseImpl(refreshTokenRepository);
        RevokeRequest request = new RevokeRequest();
        request.setRefreshToken(null);

        MessageResponse response = revokeUseCase.execute(request);

        assertThat(response.getMessage()).isEqualTo("Token revoked");
        verify(refreshTokenRepository, never()).revokeByTokenDigest(any(), any());
    }

    @Test
    void execute_withBlankRefreshToken_returnsSuccessWithoutCallingRevoke() {
        RevokeTokenUseCaseImpl revokeUseCase = new RevokeTokenUseCaseImpl(refreshTokenRepository);
        RevokeRequest request = new RevokeRequest();
        request.setRefreshToken("   ");

        MessageResponse response = revokeUseCase.execute(request);

        assertThat(response.getMessage()).isEqualTo("Token revoked");
        verify(refreshTokenRepository, never()).revokeByTokenDigest(any(), any());
    }
}
