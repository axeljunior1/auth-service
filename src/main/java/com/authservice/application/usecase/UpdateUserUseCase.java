package com.authservice.application.usecase;

import com.authservice.application.dto.request.UpdateUserRequest;
import com.authservice.application.dto.response.UserResponse;
import com.authservice.domain.model.value.UserId;

/**
 * Mise à jour d'un utilisateur (email, statut, rôles).
 */
public interface UpdateUserUseCase {

    UserResponse execute(UserId targetUserId, UpdateUserRequest request);
}
