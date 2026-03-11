package com.authservice.infrastructure.usecase;

import com.authservice.application.dto.request.LoginRequest;
import com.authservice.application.dto.response.TokenResponse;
import com.authservice.application.exception.AccountLockedException;
import com.authservice.application.exception.InvalidCredentialsException;
import com.authservice.application.exception.UserDisabledException;
import com.authservice.application.usecase.LoginUseCase;
import com.authservice.domain.model.Permission;
import com.authservice.domain.model.User;
import com.authservice.domain.model.value.TokenId;
import com.authservice.domain.model.value.Username;
import com.authservice.domain.port.PasswordEncoderPort;
import com.authservice.domain.port.RefreshTokenRepository;
import com.authservice.domain.port.TokenProvider;
import com.authservice.domain.port.UserRepository;
import com.authservice.infrastructure.util.TokenDigestUtil;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Authentification username / mot de passe : vérification, mise à jour des indicateurs de sécurité,
 * émission des tokens (access court, refresh long), persistance du refresh par digest.
 */
@Service
public class LoginUseCaseImpl implements LoginUseCase {

    private final UserRepository userRepository;
    private final PasswordEncoderPort passwordEncoder;
    private final TokenProvider tokenProvider;
    private final RefreshTokenRepository refreshTokenRepository;

    public LoginUseCaseImpl(UserRepository userRepository, PasswordEncoderPort passwordEncoder,
                            TokenProvider tokenProvider, RefreshTokenRepository refreshTokenRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Override
    public TokenResponse execute(LoginRequest request) {
        Username username = Username.of(request.getUsername().trim());
        User user = userRepository.findByUsername(username)
                .orElseThrow(InvalidCredentialsException::new);

        if (!user.isEnabled()) {
            throw new UserDisabledException();
        }
        if (user.isLocked()) {
            throw new AccountLockedException();
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        User updatedUser = userWithLoginSuccess(user);
        userRepository.save(updatedUser);

        TokenId tokenId = TokenId.generate();
        Set<String> permissions = aggregatePermissions(updatedUser);
        String accessToken = tokenProvider.generateAccessToken(
                updatedUser.getId(),
                updatedUser.getUsername().getValue(),
                updatedUser.getRoles().stream().map(r -> r.getName()).collect(Collectors.toSet()),
                permissions
        );
        String refreshToken = tokenProvider.generateRefreshToken(updatedUser.getId(), tokenId);

        com.authservice.domain.model.RefreshToken refreshTokenDomain = new com.authservice.domain.model.RefreshToken(
                tokenId,
                TokenDigestUtil.sha256Hex(refreshToken),
                updatedUser.getId(),
                Instant.now().plusSeconds(tokenProvider.getRefreshTokenValiditySeconds()),
                false,
                Instant.now()
        );
        refreshTokenRepository.save(refreshTokenDomain);

        return new TokenResponse(accessToken, refreshToken, tokenProvider.getAccessTokenValiditySeconds());
    }

    private static User userWithLoginSuccess(User user) {
        return new User(
                user.getId(),
                user.getUsername(),
                user.getPasswordHash(),
                user.getEmail(),
                user.isEnabled(),
                user.getRoles(),
                user.getCreatedAt(),
                Instant.now(),
                Instant.now(),
                0,
                null
        );
    }

    private static Set<String> aggregatePermissions(User user) {
        return user.getRoles().stream()
                .flatMap(r -> r.getPermissions().stream())
                .map(Permission::getName)
                .collect(Collectors.toSet());
    }
}
