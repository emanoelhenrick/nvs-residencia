package com.nvs.ams.services;

import java.time.Clock;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nvs.ams.domain.models.Notification;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.NotificationRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.dto.response.NotificationResponse;
import com.nvs.ams.presentation.exception.ApiException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final Clock clock;

    /** Usuários ativos com algum dos perfis informados. */
    public List<User> activeWithRole(UserRole... roles) {
        return users.findByRoleInAndActiveTrue(List.of(roles));
    }

    /**
     * Cria uma notificação para cada destinatário (sem repetir, ignorando nulos
     * e o autor da ação). Deve ser chamado dentro de uma transação.
     */
    public void send(Collection<User> recipients, String title, String text,
                     String ticketProtocol, User except) {
        Map<Long, User> unique = new LinkedHashMap<>();
        for (User recipient : recipients) {
            if (recipient == null || !recipient.isActive()) {
                continue;
            }
            if (except != null && recipient.getId().equals(except.getId())) {
                continue;
            }
            unique.putIfAbsent(recipient.getId(), recipient);
        }
        for (User recipient : unique.values()) {
            notifications.save(new Notification(recipient, title, text, ticketProtocol, clock.instant()));
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(Long userId) {
        return notifications.findByUserIdOrderByCreatedAtDescIdDesc(userId)
                .stream().map(NotificationResponse::from).toList();
    }

    @Transactional
    public void markRead(Long userId, String id) {
        Long parsed = parseId(id);
        Notification notification = notifications.findByIdAndUserId(parsed, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Notificação não encontrada."));
        notification.setRead(true);
    }

    @Transactional
    public void markAllRead(Long userId) {
        notifications.findByUserIdAndReadFalse(userId).forEach(n -> n.setRead(true));
    }

    private Long parseId(String id) {
        try {
            return Long.valueOf(id);
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Notificação não encontrada.");
        }
    }
}
