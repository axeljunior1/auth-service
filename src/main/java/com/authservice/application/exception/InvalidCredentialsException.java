package com.authservice.application.exception;

/**
 * Identifiants de connexion invalides (username ou mot de passe incorrect).
 */
public class InvalidCredentialsException extends AuthServiceException {

    public InvalidCredentialsException() {
        super("Invalid credentials");
    }
}
