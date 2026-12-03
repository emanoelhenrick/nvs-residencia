package com.nvs.ams.presentation.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nvs.ams.presentation.dto.request.ForgotPasswordRequest;
import com.nvs.ams.presentation.dto.request.LoginRequest;
import com.nvs.ams.presentation.dto.request.RegisterRequest;
import com.nvs.ams.presentation.dto.response.AuthResponse;
import com.nvs.ams.presentation.dto.response.MessageResponse;
import com.nvs.ams.presentation.dto.request.ResetPasswordRequest;
import com.nvs.ams.services.AuthService;
import com.nvs.ams.services.PasswordResetService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService service;
    private final PasswordResetService passwordReset;

    @PostMapping("/login")
    public AuthResponse login(@RequestBody LoginRequest request) {
        return service.login(request);
    }

    @PostMapping("/register")
    public ResponseEntity<MessageResponse> register(@RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.register(request));
    }

    // Resposta sempre 204: não revela se o e-mail existe. O link vai para o log (sem SMTP nesta versão).
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@RequestBody(required = false) ForgotPasswordRequest request) {
        passwordReset.requestReset(request == null ? null : request.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@RequestBody ResetPasswordRequest request) {
        passwordReset.reset(request.token(), request.password());
        return ResponseEntity.noContent().build();
    }
}
