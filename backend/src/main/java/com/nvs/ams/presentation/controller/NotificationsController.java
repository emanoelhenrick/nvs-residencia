package com.nvs.ams.presentation.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nvs.ams.domain.models.User;
import com.nvs.ams.presentation.dto.response.NotificationResponse;
import com.nvs.ams.services.NotificationService;

import lombok.RequiredArgsConstructor;

/** Notificações do usuário autenticado (a API identifica o usuário pelo token). */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationsController {

    private final NotificationService service;

    @GetMapping
    public List<NotificationResponse> list(@AuthenticationPrincipal User user) {
        return service.list(user.getId());
    }

    @PatchMapping("/{id}")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal User user, @PathVariable String id) {
        service.markRead(user.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/read-all")
    public ResponseEntity<Void> markAllRead(@AuthenticationPrincipal User user) {
        service.markAllRead(user.getId());
        return ResponseEntity.noContent().build();
    }
}
