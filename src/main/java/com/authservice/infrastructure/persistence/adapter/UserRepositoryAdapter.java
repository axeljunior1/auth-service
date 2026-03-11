package com.authservice.infrastructure.persistence.adapter;

import com.authservice.domain.model.Permission;
import com.authservice.domain.model.Role;
import com.authservice.domain.model.User;
import com.authservice.domain.model.value.UserId;
import com.authservice.domain.model.value.Username;
import com.authservice.domain.port.UserRepository;
import com.authservice.infrastructure.persistence.entity.RoleEntity;
import com.authservice.infrastructure.persistence.entity.UserEntity;
import com.authservice.infrastructure.persistence.repository.RoleJpaRepository;
import com.authservice.infrastructure.persistence.repository.UserJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Adapteur persistance : port UserRepository → JPA.
 */
@Component
public class UserRepositoryAdapter implements UserRepository {

    private final UserJpaRepository jpaRepository;
    private final RoleJpaRepository roleJpaRepository;

    public UserRepositoryAdapter(UserJpaRepository jpaRepository, RoleJpaRepository roleJpaRepository) {
        this.jpaRepository = jpaRepository;
        this.roleJpaRepository = roleJpaRepository;
    }

    @Override
    public Optional<User> findByUsername(Username username) {
        return jpaRepository.findByUsername(username.getValue())
                .map(this::toDomain);
    }

    @Override
    public Optional<User> findById(UserId id) {
        return jpaRepository.findById(id.getValue())
                .map(this::toDomain);
    }

    @Override
    public boolean existsByUsername(Username username) {
        return jpaRepository.existsByUsername(username.getValue());
    }

    @Override
    public boolean existsByEmail(String email) {
        return email != null && !email.isBlank() && jpaRepository.existsByEmail(email.trim().toLowerCase());
    }

    @Override
    public Optional<User> findByEmail(String email) {
        if (email == null || email.isBlank()) return Optional.empty();
        return jpaRepository.findByEmail(email.trim().toLowerCase()).map(this::toDomain);
    }

    @Override
    public User save(User user) {
        UserEntity entity = toEntity(user);
        UserEntity saved = jpaRepository.save(entity);
        return toDomain(saved);
    }

    @Override
    public List<User> findAllOrderByUsernameAsc(int offset, int limit) {
        int page = limit > 0 ? offset / limit : 0;
        int size = limit > 0 ? Math.min(limit, 100) : 20;
        return jpaRepository.findAllByOrderByUsernameAsc(PageRequest.of(page, size))
                .stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public long count() {
        return jpaRepository.count();
    }

    private User toDomain(UserEntity e) {
        Set<Role> roles = e.getRoles().stream()
                .map(this::roleToDomain)
                .collect(Collectors.toSet());
        return new User(
                UserId.of(e.getId()),
                Username.of(e.getUsername()),
                e.getPasswordHash(),
                e.getEmail(),
                e.isEnabled(),
                roles,
                e.getCreatedAt(),
                e.getUpdatedAt(),
                e.getLastLoginAt(),
                e.getFailedLoginAttempts(),
                e.getLockedUntil()
        );
    }

    private Role roleToDomain(RoleEntity re) {
        Set<Permission> perms = re.getPermissions().stream()
                .map(pe -> new Permission(pe.getId(), pe.getName()))
                .collect(Collectors.toSet());
        return new Role(re.getId(), re.getName(), perms);
    }

    private UserEntity toEntity(User u) {
        UserEntity e = new UserEntity();
        e.setId(u.getId().getValue());
        e.setUsername(u.getUsername().getValue());
        e.setPasswordHash(u.getPasswordHash());
        e.setEmail(u.getEmail());
        e.setEnabled(u.isEnabled());
        e.setCreatedAt(u.getCreatedAt());
        e.setUpdatedAt(u.getUpdatedAt());
        e.setLastLoginAt(u.getLastLoginAt());
        e.setFailedLoginAttempts(u.getFailedLoginAttempts());
        e.setLockedUntil(u.getLockedUntil());
        if (!u.getRoles().isEmpty()) {
            Set<Long> roleIds = u.getRoles().stream().map(Role::getId).collect(Collectors.toSet());
            e.setRoles(new HashSet<>(roleJpaRepository.findAllById(roleIds)));
        }
        return e;
    }
}
