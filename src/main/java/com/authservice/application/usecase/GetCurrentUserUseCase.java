package com.authservice.application.usecase;

import com.authservice.application.dto.response.UserResponse;
import com.authservice.domain.model.value.UserId;

/**
 * Cas d'usage : récupération du profil de l'utilisateur connecté.
 */
public interface GetCurrentUserUseCase {

    UserResponse execute(UserId userId);
}
