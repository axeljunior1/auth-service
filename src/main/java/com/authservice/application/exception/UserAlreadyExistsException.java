package com.authservice.application.exception;

/**
 * Un utilisateur existe déjà avec ce username.
 */
public class UserAlreadyExistsException extends AuthServiceException {

    public UserAlreadyExistsException() {
        super("Username already exists");
    }
}
