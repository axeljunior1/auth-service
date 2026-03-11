package com.authservice.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Requête de connexion (username + mot de passe).
 */
public class LoginRequest {

    @NotBlank(message = "username must not be blank")
    @Size(min = 1, max = 255)
    private String username;

    @NotBlank(message = "password must not be blank")
    private String password;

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
}
