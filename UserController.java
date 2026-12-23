package com.campuscore.users.controller;

import com.campuscore.users.dto.UserDtos.*;
import com.campuscore.users.model.UserEntity;
import com.campuscore.users.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/healthz")
    public Map<String, String> health() {
        return Map.of("status", "ok", "service", "campuscore-users-springboot");
    }

    @PostMapping("/api/v1/auth/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest req) {
        return userService.authenticate(req);
    }

    @GetMapping("/api/v1/users/me")
    public UserResponse me(@AuthenticationPrincipal UserEntity currentUser) {
        return userService.mapToResponse(currentUser);
    }

    @GetMapping("/api/v1/users")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public List<UserResponse> listUsers(
        @RequestParam(required = false) String role,
        @RequestParam(required = false) String search
    ) {
        return userService.searchUsers(role, search);
    }

    @PostMapping("/api/v1/users")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse createUser(@Valid @RequestBody CreateUserRequest req) {
        return userService.createUser(req);
    }

    @PatchMapping("/api/v1/users/{userId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateStatus(
        @PathVariable UUID userId,
        @Valid @RequestBody UpdateUserStatusRequest req,
        @AuthenticationPrincipal UserEntity currentAdmin
    ) {
        return userService.updateStatus(userId, req.isActive(), currentAdmin.getId());
    }

    @PutMapping("/api/v1/users/{userId}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse replaceRoles(
        @PathVariable UUID userId,
        @Valid @RequestBody UpdateUserRolesRequest req
    ) {
        return userService.replaceRoles(userId, req.roles());
    }
}