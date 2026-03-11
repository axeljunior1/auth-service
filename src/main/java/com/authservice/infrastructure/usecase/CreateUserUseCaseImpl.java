package com.authservice.infrastructure.usecase;

import com.authservice.application.dto.request.CreateUserRequest;
import com.authservice.application.dto.response.UserResponse;
import com.authservice.application.exception.EmailAlreadyExistsException;
import com.authservice.application.exception.UserAlreadyExistsException;
import com.authservice.application.exception.UnknownRoleException;
import com.authservice.application.usecase.CreateUserUseCase;
import com.authservice.application.usecase.UserMapper;
import com.authservice.domain.model.Role;
import com.authservice.domain.model.User;
import com.authservice.domain.model.value.UserId;
import com.authservice.domain.model.value.Username;
import com.authservice.domain.port.PasswordEncoderPort;
import com.authservice.domain.port.RoleRepository;
import com.authservice.domain.port.UserRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Création d'un utilisateur : unicité username, rôles résolus, mot de passe hashé.
 */
@Service
public class CreateUserUseCaseImpl implements CreateUserUseCase {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoderPort passwordEncoder;

    public CreateUserUseCaseImpl(UserRepository userRepository, RoleRepository roleRepository, PasswordEncoderPort passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public UserResponse execute(CreateUserRequest request) {
        Username username = Username.of(request.getUsername().trim());
        if (userRepository.existsByUsername(username)) {
            throw new UserAlreadyExistsException();
        }
        String emailNormalized = request.getEmail() != null ? request.getEmail().trim().toLowerCase() : null;
        if (emailNormalized != null && !emailNormalized.isBlank() && userRepository.existsByEmail(emailNormalized)) {
            throw new EmailAlreadyExistsException();
        }
        Set<String> roleNames = new HashSet<>(request.getRoles());
        Set<Role> roles = roleRepository.findByNames(roleNames);
        if (roles.size() != roleNames.size()) {
            Set<String> foundNames = roles.stream().map(Role::getName).collect(Collectors.toSet());
            String unknown = roleNames.stream().filter(n -> !foundNames.contains(n)).findFirst().orElse(null);
            throw new UnknownRoleException(unknown);
        }
        Instant now = Instant.now();
        User user = new User(
                UserId.generate(),
                username,
                passwordEncoder.encode(request.getPassword()),
                emailNormalized,
                true,
                roles,
                now,
                now,
                null,
                0,
                null
        );
        User saved = userRepository.save(user);
        return UserMapper.toResponse(saved);
    }
}
