package com.authservice.application.exception;

/**
 * Un ou plusieurs noms de rôles sont inconnus en base.
 */
public class UnknownRoleException extends AuthServiceException {

    public UnknownRoleException(String roleName) {
        super("Unknown role: " + (roleName != null ? roleName : ""));
    }
}
