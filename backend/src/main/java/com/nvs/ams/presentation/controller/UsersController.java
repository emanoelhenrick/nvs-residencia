package com.nvs.ams.presentation.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.nvs.ams.domain.models.User;
import com.nvs.ams.presentation.dto.request.CreateUserRequest;
import com.nvs.ams.presentation.dto.request.UpdateUserAccessRequest;
import com.nvs.ams.presentation.dto.response.UserResponse;
import com.nvs.ams.services.UserAdminService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UsersController {

    private final UserAdminService service;

    @GetMapping
    public List<UserResponse> list(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Boolean assignable) {
        return service.list(user.getId(), role, active, assignable);
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(
            @AuthenticationPrincipal User user,
            @RequestBody CreateUserRequest body) {
        UserResponse created = service.create(user.getId(), body);
        return ResponseEntity.status(201).body(created);
    }

    @PatchMapping("/{id}")
    public UserResponse updateAccess(
            @AuthenticationPrincipal User user,
            @PathVariable String id,
            @RequestBody UpdateUserAccessRequest body) {
        return service.updateAccess(user.getId(), id, body);
    }

    @DeleteMapping("/{id}")
    public UserResponse delete(
            @AuthenticationPrincipal User user,
            @PathVariable String id) {
        return service.delete(user.getId(), id);
    }
}
