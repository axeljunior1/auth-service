package com.authservice.application.exception;

/**
 * Refresh token déjà révoqué (réutilisation ou replay).
 */
public class TokenRevokedException extends AuthServiceException {

    public TokenRevokedException() {
        super("Token has been revoked");
    }
}
