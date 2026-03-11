package com.authservice.domain.model;

import java.util.Collections;
import java.util.Objects;
import java.util.Set;

/**
 * Rôle métier (USER, ADMIN, etc.) avec ses permissions.
 */
public class Role {

    private final Long id;
    private final String name;
    private final Set<Permission> permissions;

    public Role(Long id, String name, Set<Permission> permissions) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Set<Permission> getPermissions() {
        return Collections.unmodifiableSet(permissions);
    }
}
