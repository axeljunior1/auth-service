package com.authservice.application.exception;

/**
 * Exception métier de base du service d'authentification.
 */
public class AuthServiceException extends RuntimeException {

    public AuthServiceException(String message) {
        super(message);
    }

    public AuthServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
