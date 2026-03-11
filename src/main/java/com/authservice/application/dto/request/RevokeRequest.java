package com.authservice.application.dto.request;

/**
 * Requête de révocation / logout. refreshToken optionnel : si absent, réponse 200 (idempotent).
 */
public class RevokeRequest {

    private String refreshToken;

    public String getRefreshToken() {
        return refreshToken;
    }

    public void setRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }
}
