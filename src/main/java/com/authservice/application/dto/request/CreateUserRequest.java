package com.authservice.application.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Requête de création d'un utilisateur.
 */
public class CreateUserRequest {

    @NotBlank(message = "username must not be blank")
    @Size(min = 1, max = 255)
    @Pattern(regexp = "^[a-zA-Z0-9_.-]+$", message = "username must be alphanumeric with optional . _ -")
    private String username;

    @NotBlank(message = "password must not be blank")
    @Size(min = 8)
    private String password;

    @Email
    private String email;

    @NotNull(message = "roles must not be null")
    @NotEmpty(message = "at least one role is required")
    private List<String> roles;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public List<String> getRoles() {
        return roles;
    }

    public void setRoles(List<String> roles) {
        this.roles = roles;
    }
}
