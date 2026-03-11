package com.authservice.api.controller;

import com.authservice.api.constant.ApiPaths;
import com.authservice.application.dto.request.CreateUserRequest;
import com.authservice.application.dto.request.UpdateUserRequest;
import com.authservice.application.dto.response.UserPageResponse;
import com.authservice.application.dto.response.UserResponse;
import com.authservice.application.usecase.CreateUserUseCase;
import com.authservice.application.usecase.GetUserByIdUseCase;
import com.authservice.application.usecase.ListUsersUseCase;
import com.authservice.application.usecase.UpdateUserUseCase;
import com.authservice.domain.model.value.UserId;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Endpoints utilisateurs. Délégation aux use cases uniquement.
 * POST /api/users : inscription (public). GET/PUT : protégés par permissions.
 */
@RestController
@RequestMapping(ApiPaths.USERS)
public class UserController {

    private final CreateUserUseCase createUserUseCase;
    private final GetUserByIdUseCase getUserByIdUseCase;
    private final UpdateUserUseCase updateUserUseCase;
    private final ListUsersUseCase listUsersUseCase;

    public UserController(CreateUserUseCase createUserUseCase, GetUserByIdUseCase getUserByIdUseCase,
                          UpdateUserUseCase updateUserUseCase, ListUsersUseCase listUsersUseCase) {
        this.createUserUseCase = createUserUseCase;
        this.getUserByIdUseCase = getUserByIdUseCase;
        this.updateUserUseCase = updateUserUseCase;
        this.listUsersUseCase = listUsersUseCase;
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        UserResponse created = createUserUseCase.execute(request);
        return ResponseEntity.status(201).body(created);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority(T(com.authservice.application.constant.PermissionNames).USER_READ)")
    public ResponseEntity<UserResponse> getById(@PathVariable UUID id) {
        UserResponse user = getUserByIdUseCase.execute(UserId.of(id));
        return ResponseEntity.ok(user);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority(T(com.authservice.application.constant.PermissionNames).USER_WRITE)")
    public ResponseEntity<UserResponse> update(@PathVariable UUID id, @Valid @RequestBody UpdateUserRequest request) {
        UserResponse updated = updateUserUseCase.execute(UserId.of(id), request);
        return ResponseEntity.ok(updated);
    }

    @GetMapping
    @PreAuthorize("hasAuthority(T(com.authservice.application.constant.PermissionNames).USER_READ)")
    public ResponseEntity<UserPageResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(listUsersUseCase.execute(page, size));
    }
}
