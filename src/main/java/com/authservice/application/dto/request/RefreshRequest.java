package com.authservice.application.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * Requête d'échange d'un refresh token contre de nouveaux tokens.
 */
public class RefreshRequest {

    @NotBlank(message = "refreshToken must not be blank")
    private String refreshToken;

    public String getRefreshToken() {
        return refreshToken;
    }

    public void setRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }
}
