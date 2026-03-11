package com.authservice.application.usecase;

import com.authservice.application.dto.request.RefreshRequest;
import com.authservice.application.dto.response.TokenResponse;

/**
 * Cas d'usage : échange d'un refresh token valide contre de nouveaux tokens (rotation).
 */
public interface RefreshTokenUseCase {

    TokenResponse execute(RefreshRequest request);
}
