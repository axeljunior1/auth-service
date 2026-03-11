package com.authservice.infrastructure.usecase;

import com.authservice.application.dto.response.UserResponse;
import com.authservice.application.exception.UserNotFoundException;
import com.authservice.application.usecase.GetCurrentUserUseCase;
import com.authservice.application.usecase.UserMapper;
import com.authservice.domain.model.value.UserId;
import com.authservice.domain.port.UserRepository;
import org.springframework.stereotype.Service;

/**
 * Profil de l'utilisateur connecté (pas de mot de passe ni indicateurs sensibles dans la réponse).
 */
@Service
public class GetCurrentUserUseCaseImpl implements GetCurrentUserUseCase {

    private final UserRepository userRepository;

    public GetCurrentUserUseCaseImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserResponse execute(UserId userId) {
        return userRepository.findById(userId)
                .map(UserMapper::toResponse)
                .orElseThrow(UserNotFoundException::new);
    }
}
