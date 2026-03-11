package com.authservice.api.controller;

import com.authservice.api.constant.ApiPaths;
import com.authservice.api.handler.ErrorResponse;
import com.authservice.application.dto.request.LoginRequest;
import com.authservice.application.dto.request.RefreshRequest;
import com.authservice.application.dto.request.RevokeRequest;
import com.authservice.application.dto.response.MessageResponse;
import com.authservice.application.dto.response.TokenResponse;
import com.authservice.application.dto.response.UserResponse;
import com.authservice.application.usecase.GetCurrentUserUseCase;
import com.authservice.application.usecase.LoginUseCase;
import com.authservice.application.usecase.RefreshTokenUseCase;
import com.authservice.application.usecase.RevokeTokenUseCase;
import com.authservice.domain.model.value.UserId;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints d'authentification : login, refresh, revoke, me. Délégation aux use cases uniquement.
 */
@RestController
@RequestMapping(ApiPaths.AUTH)
public class AuthController {

    private final LoginUseCase loginUseCase;
    private final RefreshTokenUseCase refreshTokenUseCase;
    private final RevokeTokenUseCase revokeTokenUseCase;
    private final GetCurrentUserUseCase getCurrentUserUseCase;

    public AuthController(LoginUseCase loginUseCase, RefreshTokenUseCase refreshTokenUseCase,
                          RevokeTokenUseCase revokeTokenUseCase, GetCurrentUserUseCase getCurrentUserUseCase) {
        this.loginUseCase = loginUseCase;
        this.refreshTokenUseCase = refreshTokenUseCase;
        this.revokeTokenUseCase = revokeTokenUseCase;
        this.getCurrentUserUseCase = getCurrentUserUseCase;
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(loginUseCase.execute(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(refreshTokenUseCase.execute(request));
    }

    @PostMapping("/revoke")
    public ResponseEntity<MessageResponse> revoke(@Valid @RequestBody RevokeRequest request) {
        return ResponseEntity.ok(revokeTokenUseCase.execute(request));
    }

    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout(@Valid @RequestBody RevokeRequest request) {
        return ResponseEntity.ok(revokeTokenUseCase.execute(request));
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(@AuthenticationPrincipal UserId userId) {
        if (userId == null) {
            return ResponseEntity.status(401)
                    .body(ErrorResponse.of(401, "Unauthorized", "Authentication required"));
        }
        return ResponseEntity.ok(getCurrentUserUseCase.execute(userId));
    }
}
