package com.authservice.application.exception;

/**
 * Un compte existe déjà avec cet email.
 */
public class EmailAlreadyExistsException extends AuthServiceException {

    public EmailAlreadyExistsException() {
        super("Email already in use");
    }
}
