package com.authservice.application.exception;

/**
 * Token JWT expiré.
 */
public class TokenExpiredException extends AuthServiceException {

    public TokenExpiredException() {
        super("Token expired");
    }
}
