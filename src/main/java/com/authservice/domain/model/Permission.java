package com.authservice.domain.model;

import java.util.Objects;

/**
 * Permission (scope) métier, ex. user:read, user:write.
 */
public class Permission {

    private final Long id;
    private final String name;

    public Permission(Long id, String name) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
