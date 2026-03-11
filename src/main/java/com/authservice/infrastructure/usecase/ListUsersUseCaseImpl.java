package com.authservice.infrastructure.usecase;

import com.authservice.application.dto.response.UserPageResponse;
import com.authservice.application.dto.response.UserResponse;
import com.authservice.application.usecase.ListUsersUseCase;
import com.authservice.application.usecase.UserMapper;
import com.authservice.domain.port.UserRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Liste paginée des utilisateurs (réponses sans mot de passe).
 */
@Service
public class ListUsersUseCaseImpl implements ListUsersUseCase {

    private static final int MAX_SIZE = 100;
    private static final int DEFAULT_SIZE = 20;

    private final UserRepository userRepository;

    public ListUsersUseCaseImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserPageResponse execute(int page, int size) {
        int safeSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        int safePage = Math.max(0, page);
        int offset = safePage * safeSize;
        long total = userRepository.count();
        List<UserResponse> content = userRepository.findAllOrderByUsernameAsc(offset, safeSize).stream()
                .map(UserMapper::toResponse)
                .collect(Collectors.toList());
        UserPageResponse response = new UserPageResponse();
        response.setContent(content);
        response.setTotalElements(total);
        response.setTotalPages((int) Math.ceil((double) total / safeSize));
        response.setNumber(safePage);
        response.setSize(safeSize);
        return response;
    }
}
