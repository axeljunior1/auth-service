package com.authservice.infrastructure.persistence.adapter;

import com.authservice.domain.model.Permission;
import com.authservice.domain.model.Role;
import com.authservice.domain.port.RoleRepository;
import com.authservice.infrastructure.persistence.entity.PermissionEntity;
import com.authservice.infrastructure.persistence.entity.RoleEntity;
import com.authservice.infrastructure.persistence.repository.RoleJpaRepository;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Adapteur : port RoleRepository → JPA. Résolution des rôles par noms.
 */
@Component
public class RoleRepositoryAdapter implements RoleRepository {

    private final RoleJpaRepository jpaRepository;

    public RoleRepositoryAdapter(RoleJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Set<Role> findByNames(Set<String> names) {
        if (names == null || names.isEmpty()) {
            return Set.of();
        }
        return jpaRepository.findByNameIn(names).stream()
                .map(this::toDomain)
                .collect(Collectors.toSet());
    }

    private Role toDomain(RoleEntity e) {
        Set<Permission> perms = e.getPermissions() == null ? Set.of() : e.getPermissions().stream()
                .map(pe -> new Permission(pe.getId(), pe.getName()))
                .collect(Collectors.toSet());
        return new Role(e.getId(), e.getName(), perms);
    }
}
