package com.authservice.domain.model.value;

import java.util.Objects;

/**
 * Identifiant de connexion utilisateur (domaine).
 */
public final class Username {

    private final String value;

    public Username(String value) {
        this.value = Objects.requireNonNull(value, "username").trim();
        if (this.value.isEmpty()) {
            throw new IllegalArgumentException("username must not be blank");
        }
    }

    public static Username of(String value) {
        return new Username(value);
    }

    public String getValue() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Username username = (Username) o;
        return value.equals(username.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }
}
