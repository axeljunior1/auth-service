package com.authservice.application.usecase;

import com.authservice.application.dto.request.LoginRequest;
import com.authservice.application.dto.response.TokenResponse;

/**
 * Cas d'usage : authentification par username/password, émission des tokens.
 */
public interface LoginUseCase {

    TokenResponse execute(LoginRequest request);
}
