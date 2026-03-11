package com.authservice.infrastructure.password;

import com.authservice.domain.port.PasswordEncoderPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Adapteur BCrypt pour le port PasswordEncoderPort.
 * Facteur de coût borné (10–12) pour éviter une config trop faible ou trop coûteuse.
 */
@Component
public class BCryptPasswordEncoderAdapter implements PasswordEncoderPort {

    private static final int MIN_STRENGTH = 10;
    private static final int MAX_STRENGTH = 12;
    private static final int DEFAULT_STRENGTH = 10;

    private final PasswordEncoder delegate;

    public BCryptPasswordEncoderAdapter(@Value("${app.security.bcrypt-strength:10}") int strength) {
        int safe = strength < MIN_STRENGTH ? DEFAULT_STRENGTH : (Math.min(strength, MAX_STRENGTH));
        this.delegate = new BCryptPasswordEncoder(safe);
    }

    @Override
    public String encode(String rawPassword) {
        return delegate.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String encodedPassword) {
        return delegate.matches(rawPassword, encodedPassword);
    }
}
