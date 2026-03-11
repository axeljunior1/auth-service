package com.authservice.application.usecase;

import com.authservice.application.dto.response.UserResponse;
import com.authservice.domain.model.User;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Mapping User (domaine) → UserResponse. Jamais de mot de passe ni failedLoginAttempts exposés.
 */
public final class UserMapper {

    private UserMapper() {
    }

    public static UserResponse toResponse(User user) {
        UserResponse r = new UserResponse();
        r.setId(user.getId().getValue());
        r.setUsername(user.getUsername().getValue());
        r.setEmail(user.getEmail());
        r.setEnabled(user.isEnabled());
        r.setRoles(user.getRoles().stream().map(com.authservice.domain.model.Role::getName).collect(Collectors.toList()));
        r.setPermissions(aggregatePermissions(user));
        r.setCreatedAt(user.getCreatedAt());
        r.setUpdatedAt(user.getUpdatedAt());
        r.setLastLoginAt(user.getLastLoginAt());
        r.setLockedUntil(user.getLockedUntil());
        return r;
    }

    private static List<String> aggregatePermissions(User user) {
        return user.getRoles().stream()
                .flatMap(role -> role.getPermissions().stream().map(com.authservice.domain.model.Permission::getName))
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }
}
