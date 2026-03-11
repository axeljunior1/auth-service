package com.authservice.application.dto.request;

import jakarta.validation.constraints.Email;

import java.time.Instant;
import java.util.List;

/**
 * Requête de mise à jour partielle (seuls les champs non null sont mis à jour).
 */
public class UpdateUserRequest {

    @Email(message = "email must be valid")
    private String email;

    private Boolean enabled;

    /** Si fourni, doit contenir au moins un rôle. */
    private List<String> roles;

    /** Permet le déverrouillage manuel (null = déverrouiller, Instant dans le futur = verrouiller). */
    private Instant lockedUntil;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public List<String> getRoles() {
        return roles;
    }

    public void setRoles(List<String> roles) {
        this.roles = roles;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public void setLockedUntil(Instant lockedUntil) {
        this.lockedUntil = lockedUntil;
    }
}
