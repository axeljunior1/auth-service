package com.authservice.application.usecase;

import com.authservice.application.dto.request.RevokeRequest;
import com.authservice.application.dto.response.MessageResponse;

/**
 * Cas d'usage : révocation d'un refresh token (logout).
 */
public interface RevokeTokenUseCase {

    MessageResponse execute(RevokeRequest request);
}
