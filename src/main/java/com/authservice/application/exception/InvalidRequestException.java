package com.authservice.application.exception;

/**
 * Requête invalide (règles métier, ex. liste de rôles vide).
 */
public class InvalidRequestException extends AuthServiceException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
