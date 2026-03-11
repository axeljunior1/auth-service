package com.authservice.application.usecase;

import com.authservice.application.dto.request.CreateUserRequest;
import com.authservice.application.dto.response.UserResponse;

/**
 * Cas d'usage : création d'un utilisateur (registration ou admin).
 */
public interface CreateUserUseCase {

    UserResponse execute(CreateUserRequest request);
}
