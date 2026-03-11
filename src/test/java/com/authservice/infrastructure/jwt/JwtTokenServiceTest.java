package com.authservice.infrastructure.jwt;

import com.authservice.domain.model.value.AccessTokenClaims;
import com.authservice.domain.model.value.RefreshTokenClaims;
import com.authservice.domain.model.value.TokenId;
import com.authservice.domain.model.value.UserId;
import com.authservice.infrastructure.config.JwtProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests de la logique JWT : génération, validation, expiration, mauvaise signature.
 */
class JwtTokenServiceTest {

    private static final String SECRET_32 = "test-secret-min-32-bytes-for-hs256-xx";
    private static final long ACCESS_VALIDITY = 60L;
    private static final long REFRESH_VALIDITY = 120L;

    private JwtTokenService jwtTokenService;

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties();
        props.setSecret(SECRET_32);
        props.setAccessTokenValiditySeconds(ACCESS_VALIDITY);
        props.setRefreshTokenValiditySeconds(REFRESH_VALIDITY);
        jwtTokenService = new JwtTokenService(props);
    }

    @Test
    void generateAccessToken_andValidate_returnsClaims() {
        UserId userId = UserId.of(UUID.randomUUID());
        String username = "alice";
        Set<String> permissions = Set.of("user:read", "user:write");

        String token = jwtTokenService.generateAccessToken(userId, username, Set.of("USER"), permissions);
        assertThat(token).isNotBlank();

        var claimsOpt = jwtTokenService.validateAccessToken(token);
        assertThat(claimsOpt).isPresent();
        AccessTokenClaims claims = claimsOpt.get();
        assertThat(claims.getUserId()).isEqualTo(userId);
        assertThat(claims.getUsername()).isEqualTo(username);
        assertThat(claims.getAuthorities()).containsExactlyInAnyOrder("user:read", "user:write");
    }

    @Test
    void generateRefreshToken_andValidate_returnsClaims() {
        UserId userId = UserId.of(UUID.randomUUID());
        TokenId tokenId = TokenId.generate();

        String token = jwtTokenService.generateRefreshToken(userId, tokenId);
        assertThat(token).isNotBlank();

        var claimsOpt = jwtTokenService.validateRefreshToken(token);
        assertThat(claimsOpt).isPresent();
        RefreshTokenClaims claims = claimsOpt.get();
        assertThat(claims.getUserId()).isEqualTo(userId);
        assertThat(claims.getTokenId()).isEqualTo(tokenId);
    }

    @Test
    void validateAccessToken_withWrongSignature_returnsEmpty() {
        JwtProperties otherProps = new JwtProperties();
        otherProps.setSecret("other-secret-min-32-bytes-for-hs256-xx");
        otherProps.setAccessTokenValiditySeconds(ACCESS_VALIDITY);
        otherProps.setRefreshTokenValiditySeconds(REFRESH_VALIDITY);
        JwtTokenService otherService = new JwtTokenService(otherProps);

        UserId userId = UserId.of(UUID.randomUUID());
        String token = otherService.generateAccessToken(userId, "alice", Set.of(), Set.of("user:read"));

        var claimsOpt = jwtTokenService.validateAccessToken(token);
        assertThat(claimsOpt).isEmpty();
    }

    @Test
    void validateRefreshToken_withWrongSignature_returnsEmpty() {
        JwtProperties otherProps = new JwtProperties();
        otherProps.setSecret("other-secret-min-32-bytes-for-hs256-xx");
        otherProps.setAccessTokenValiditySeconds(ACCESS_VALIDITY);
        otherProps.setRefreshTokenValiditySeconds(REFRESH_VALIDITY);
        JwtTokenService otherService = new JwtTokenService(otherProps);

        String token = otherService.generateRefreshToken(UserId.of(UUID.randomUUID()), TokenId.generate());
        var claimsOpt = jwtTokenService.validateRefreshToken(token);
        assertThat(claimsOpt).isEmpty();
    }

    @Test
    void validateAccessToken_withTamperedToken_returnsEmpty() {
        UserId userId = UserId.of(UUID.randomUUID());
        String token = jwtTokenService.generateAccessToken(userId, "alice", Set.of(), Set.of("user:read"));
        String tampered = token.substring(0, token.length() - 2) + "xx";

        var claimsOpt = jwtTokenService.validateAccessToken(tampered);
        assertThat(claimsOpt).isEmpty();
    }

    @Test
    void validateAccessToken_withEmptyOrNull_returnsEmpty() {
        assertThat(jwtTokenService.validateAccessToken("")).isEmpty();
        assertThat(jwtTokenService.validateAccessToken("invalid.not.jwt")).isEmpty();
    }

    @Test
    void validateRefreshToken_withAccessToken_returnsEmpty() {
        UserId userId = UserId.of(UUID.randomUUID());
        String accessToken = jwtTokenService.generateAccessToken(userId, "alice", Set.of(), Set.of("user:read"));
        var claimsOpt = jwtTokenService.validateRefreshToken(accessToken);
        assertThat(claimsOpt).isEmpty();
    }

    @Test
    void getAccessTokenValiditySeconds_returnsConfig() {
        assertThat(jwtTokenService.getAccessTokenValiditySeconds()).isEqualTo(ACCESS_VALIDITY);
    }

    @Test
    void getRefreshTokenValiditySeconds_returnsConfig() {
        assertThat(jwtTokenService.getRefreshTokenValiditySeconds()).isEqualTo(REFRESH_VALIDITY);
    }

    @Test
    void constructor_withShortSecret_throws() {
        JwtProperties shortSecret = new JwtProperties();
        shortSecret.setSecret("short");
        shortSecret.setAccessTokenValiditySeconds(60);
        shortSecret.setRefreshTokenValiditySeconds(120);
        assertThat(org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> new JwtTokenService(shortSecret)))
                .hasMessageContaining("32");
    }
}
