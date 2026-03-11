package com.authservice.application.exception;

/**
 * Compte temporairement verrouillé (trop d'échecs de connexion).
 */
public class AccountLockedException extends AuthServiceException {

    public AccountLockedException() {
        super("Account is temporarily locked");
    }
}
