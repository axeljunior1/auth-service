package com.authservice.infrastructure.usecase;

import com.authservice.application.dto.response.UserResponse;
import com.authservice.application.exception.UserNotFoundException;
import com.authservice.application.usecase.GetUserByIdUseCase;
import com.authservice.application.usecase.UserMapper;
import com.authservice.domain.model.value.UserId;
import com.authservice.domain.port.UserRepository;
import org.springframework.stereotype.Service;

@Service
public class GetUserByIdUseCaseImpl implements GetUserByIdUseCase {

    private final UserRepository userRepository;

    public GetUserByIdUseCaseImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserResponse execute(UserId userId) {
        return userRepository.findById(userId)
                .map(UserMapper::toResponse)
                .orElseThrow(UserNotFoundException::new);
    }
}
