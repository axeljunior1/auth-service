package com.authservice.infrastructure.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests du calcul de digest SHA-256 des refresh tokens.
 */
class TokenDigestUtilTest {

    @Test
    void sha256Hex_isDeterministic() {
        String token = "my-refresh-token-value";
        String d1 = TokenDigestUtil.sha256Hex(token);
        String d2 = TokenDigestUtil.sha256Hex(token);
        assertThat(d1).isEqualTo(d2);
    }

    @Test
    void sha256Hex_returns64HexCharacters() {
        String digest = TokenDigestUtil.sha256Hex("any-token");
        assertThat(digest).hasSize(64).matches("^[a-f0-9]+$");
    }

    @Test
    void sha256Hex_differentInputs_differentDigests() {
        String d1 = TokenDigestUtil.sha256Hex("token1");
        String d2 = TokenDigestUtil.sha256Hex("token2");
        assertThat(d1).isNotEqualTo(d2);
    }

    @Test
    void sha256Hex_null_throws() {
        assertThatThrownBy(() -> TokenDigestUtil.sha256Hex(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rawToken");
    }

    @Test
    void sha256Hex_empty_throws() {
        assertThatThrownBy(() -> TokenDigestUtil.sha256Hex(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rawToken");
    }
}
