package com.authservice.application.exception;

/**
 * Utilisateur non trouvé.
 */
public class UserNotFoundException extends AuthServiceException {

    public UserNotFoundException() {
        super("User not found");
    }
}
