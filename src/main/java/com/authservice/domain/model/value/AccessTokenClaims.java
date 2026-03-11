package com.authservice.domain.model.value;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Claims extraits d'un access token JWT valide (domaine).
 */
public final class AccessTokenClaims {

    private final UserId userId;
    private final String username;
    private final List<String> authorities;

    public AccessTokenClaims(UserId userId, String username, List<String> authorities) {
        this.userId = Objects.requireNonNull(userId, "userId");
        this.username = Objects.requireNonNull(username, "username");
        this.authorities = authorities == null ? List.of() : List.copyOf(authorities);
    }

    public UserId getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public List<String> getAuthorities() {
        return Collections.unmodifiableList(authorities);
    }
}
