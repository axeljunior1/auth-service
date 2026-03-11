package com.authservice.domain.port;

import com.authservice.domain.model.value.AccessTokenClaims;
import com.authservice.domain.model.value.RefreshTokenClaims;
import com.authservice.domain.model.value.TokenId;
import com.authservice.domain.model.value.UserId;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Port de génération et validation des JWT (domaine).
 */
public interface TokenProvider {

    String generateAccessToken(UserId userId, String username, Set<String> roles, Set<String> permissions);

    String generateRefreshToken(UserId userId, TokenId tokenId);

    Optional<AccessTokenClaims> validateAccessToken(String token);

    Optional<RefreshTokenClaims> validateRefreshToken(String token);

    long getAccessTokenValiditySeconds();

    long getRefreshTokenValiditySeconds();
}
