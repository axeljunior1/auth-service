package com.authservice.application.usecase;

import com.authservice.application.dto.response.UserPageResponse;

/**
 * Liste paginée des utilisateurs.
 */
public interface ListUsersUseCase {

    UserPageResponse execute(int page, int size);
}
