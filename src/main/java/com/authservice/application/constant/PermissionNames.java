package com.authservice.application.constant;

/**
 * Noms de permissions (scopes) pour l'autorisation fine.
 * Doivent être alignés avec la table {@code permissions} et le claim JWT {@code permissions}.
 * Utiliser dans @PreAuthorize : hasAuthority(T(com.authservice.application.constant.PermissionNames).USER_READ)
 */
public final class PermissionNames {

    public static final String USER_READ = "user:read";
    public static final String USER_WRITE = "user:write";
    public static final String USER_DELETE = "user:delete";

    private PermissionNames() {
    }
}
