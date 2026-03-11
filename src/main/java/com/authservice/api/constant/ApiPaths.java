package com.authservice.api.constant;

/**
 * Chemins d'API (éviter les chaînes en dur dans les contrôleurs et la sécurité).
 */
public final class ApiPaths {

    public static final String API = "/api";
    public static final String AUTH = API + "/auth";
    public static final String LOGIN = AUTH + "/login";
    public static final String REFRESH = AUTH + "/refresh";
    public static final String REVOKE = AUTH + "/revoke";
    public static final String LOGOUT = AUTH + "/logout";
    public static final String ME = AUTH + "/me";
    public static final String USERS = API + "/users";

    private ApiPaths() {
    }
}
