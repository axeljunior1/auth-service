package com.authservice.application.exception;

/**
 * Token JWT invalide (signature, format, etc.).
 */
public class InvalidTokenException extends AuthServiceException {

    public InvalidTokenException() {
        super("Invalid token");
    }

    public InvalidTokenException(String message) {
        super(message);
    }
}
