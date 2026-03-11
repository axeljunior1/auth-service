package com.authservice.domain.model;

import com.authservice.domain.model.value.UserId;
import com.authservice.domain.model.value.Username;

import java.time.Instant;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;

/**
 * Utilisateur métier (domaine). Mot de passe toujours hashé, jamais exposé.
 * Indicateurs de sécurité : verrouillage et suivi des échecs de connexion.
 */
public class User {

    private final UserId id;
    private final Username username;
    private final String passwordHash;
    private final String email;
    private final boolean enabled;
    private final Set<Role> roles;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final Instant lastLoginAt;
    private final int failedLoginAttempts;
    private final Instant lockedUntil;

    public User(UserId id, Username username, String passwordHash, String email,
                 boolean enabled, Set<Role> roles, Instant createdAt, Instant updatedAt,
                 Instant lastLoginAt, int failedLoginAttempts, Instant lockedUntil) {
        this.id = Objects.requireNonNull(id, "id");
        this.username = Objects.requireNonNull(username, "username");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        this.email = email;
        this.enabled = enabled;
        this.roles = roles == null ? Set.of() : Set.copyOf(roles);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        this.lastLoginAt = lastLoginAt;
        this.failedLoginAttempts = failedLoginAttempts < 0 ? 0 : failedLoginAttempts;
        this.lockedUntil = lockedUntil;
    }

    public UserId getId() {
        return id;
    }

    public Username getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getEmail() {
        return email;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Set<Role> getRoles() {
        return Collections.unmodifiableSet(roles);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public int getFailedLoginAttempts() {
        return failedLoginAttempts;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    /** True si le compte est verrouillé (lockedUntil dans le futur). */
    public boolean isLocked() {
        return lockedUntil != null && lockedUntil.isAfter(Instant.now());
    }
}
