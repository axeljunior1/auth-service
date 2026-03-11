package com.authservice.domain.port;

/**
 * Port de hashage et vérification des mots de passe (domaine).
 */
public interface PasswordEncoderPort {

    String encode(String rawPassword);

    boolean matches(String rawPassword, String encodedPassword);
}
