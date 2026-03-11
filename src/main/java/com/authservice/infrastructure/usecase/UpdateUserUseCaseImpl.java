package com.authservice.infrastructure.usecase;

import com.authservice.application.dto.request.UpdateUserRequest;
import com.authservice.application.dto.response.UserResponse;
import com.authservice.application.exception.EmailAlreadyExistsException;
import com.authservice.application.exception.InvalidRequestException;
import com.authservice.application.exception.UnknownRoleException;
import com.authservice.application.exception.UserNotFoundException;
import com.authservice.application.usecase.UpdateUserUseCase;
import com.authservice.application.usecase.UserMapper;
import com.authservice.domain.model.Role;
import com.authservice.domain.model.User;
import com.authservice.domain.model.value.UserId;
import com.authservice.domain.port.RoleRepository;
import com.authservice.domain.port.UserRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Mise à jour partielle : email, enabled, rôles. Jamais le mot de passe ni le username.
 */
@Service
public class UpdateUserUseCaseImpl implements UpdateUserUseCase {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public UpdateUserUseCaseImpl(UserRepository userRepository, RoleRepository roleRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    @Override
    public UserResponse execute(UserId targetUserId, UpdateUserRequest request) {
        User existing = userRepository.findById(targetUserId).orElseThrow(UserNotFoundException::new);
        String email = request.getEmail() != null ? request.getEmail().trim().toLowerCase() : existing.getEmail();
        if (request.getEmail() != null && !email.equals(existing.getEmail())
                && userRepository.findByEmail(email).filter(u -> !u.getId().equals(targetUserId)).isPresent()) {
            throw new EmailAlreadyExistsException();
        }
        Boolean enabledOpt = request.getEnabled();
        boolean enabled = enabledOpt != null ? enabledOpt : existing.isEnabled();
        Instant lockedUntil = request.getLockedUntil() != null ? request.getLockedUntil() : existing.getLockedUntil();
        Set<Role> roles = existing.getRoles();
        if (request.getRoles() != null) {
            if (request.getRoles().isEmpty()) {
                throw new InvalidRequestException("At least one role is required when updating roles");
            }
            Set<String> roleNames = new HashSet<>(request.getRoles());
            roles = roleRepository.findByNames(roleNames);
            if (roles.size() != roleNames.size()) {
                Set<String> foundNames = roles.stream().map(Role::getName).collect(Collectors.toSet());
                String unknown = roleNames.stream().filter(n -> !foundNames.contains(n)).findFirst().orElse(null);
                throw new UnknownRoleException(unknown);
            }
        }
        Instant now = Instant.now();
        User updated = new User(
                existing.getId(),
                existing.getUsername(),
                existing.getPasswordHash(),
                email,
                enabled,
                roles,
                existing.getCreatedAt(),
                now,
                existing.getLastLoginAt(),
                existing.getFailedLoginAttempts(),
                lockedUntil
        );
        User saved = userRepository.save(updated);
        return UserMapper.toResponse(saved);
    }
}
