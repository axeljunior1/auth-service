package com.authservice.infrastructure.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Calcul du digest SHA-256 des refresh tokens pour stockage (jamais le token en clair en base).
 */
public final class TokenDigestUtil {

    private static final String ALGORITHM = "SHA-256";

    private TokenDigestUtil() {
    }

    /**
     * Digest hex (64 caractères) du token. Déterministe pour un même input.
     */
    public static String sha256Hex(String rawToken) {
        if (rawToken == null || rawToken.isEmpty()) {
            throw new IllegalArgumentException("rawToken must not be null or empty");
        }
        try {
            MessageDigest md = MessageDigest.getInstance(ALGORITHM);
            byte[] digest = md.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(ALGORITHM + " not available", e);
        }
    }
}
