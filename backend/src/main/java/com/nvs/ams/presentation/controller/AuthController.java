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
import com.nvs.ams.services.AuthService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService service;

    @PostMapping("/login")
    public AuthResponse login(@RequestBody LoginRequest request) {
        return service.login(request);
    }

    @PostMapping("/register")
    public ResponseEntity<MessageResponse> register(@RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.register(request));
    }

    // Resposta sempre 204: não revela se o e-mail existe. (Sem envio de e-mail nesta versão.)
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@RequestBody(required = false) ForgotPasswordRequest request) {
        return ResponseEntity.noContent().build();
    }
}
