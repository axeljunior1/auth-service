package com.authservice.application.usecase;

import com.authservice.application.dto.response.UserResponse;
import com.authservice.domain.model.value.UserId;

/**
 * Récupération d'un utilisateur par son identifiant (admin ou soi-même).
 */
public interface GetUserByIdUseCase {

    UserResponse execute(UserId userId);
}
