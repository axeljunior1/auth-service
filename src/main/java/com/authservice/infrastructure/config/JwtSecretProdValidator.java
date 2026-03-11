package com.authservice.infrastructure.config;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.Arrays;

/**
 * Au démarrage, en profil "prod", refuse d'exécuter si le secret JWT est encore la valeur par défaut.
 * Évite de déployer en production avec un secret prévisible.
 */
@Component
public class JwtSecretProdValidator {

    private static final String DEFAULT_SECRET = "dev-secret-min-256-bits-for-hs256-please-change-in-production";

    private final JwtProperties jwtProperties;
    private final Environment environment;

    public JwtSecretProdValidator(JwtProperties jwtProperties, Environment environment) {
        this.jwtProperties = jwtProperties;
        this.environment = environment;
    }

    @PostConstruct
    public void validate() {
        boolean prod = Arrays.stream(environment.getActiveProfiles()).anyMatch("prod"::equals);
        if (!prod) return;
        if (DEFAULT_SECRET.equals(jwtProperties.getSecret())) {
            throw new IllegalStateException(
                    "In production (profile 'prod'), JWT secret must not be the default value. Set JWT_SECRET to a strong secret.");
        }
    }
}
