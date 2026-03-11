package com.authservice.application.exception;

/**
 * Compte utilisateur désactivé.
 */
public class UserDisabledException extends AuthServiceException {

    public UserDisabledException() {
        super("Account is disabled");
    }
}
