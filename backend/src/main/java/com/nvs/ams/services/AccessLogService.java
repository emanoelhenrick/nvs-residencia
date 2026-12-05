package com.nvs.ams.services;

import java.time.Clock;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nvs.ams.domain.models.AccessLog;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.AccessLogRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.dto.response.AccessLogResponse;
import com.nvs.ams.presentation.exception.ApiException;
import com.nvs.ams.services.support.Rules;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AccessLogService {

    private final AccessLogRepository logs;
    private final UserRepository users;
    private final Clock clock;

    /** Registra uma alteração de acesso (deve rodar dentro da transação da alteração). */
    public void record(String by, String title, String text) {
        logs.save(new AccessLog(clock.instant(), by, title, text));
    }

    @Transactional(readOnly = true)
    public List<AccessLogResponse> list(Long userId, Integer limit) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Usuário não encontrado."));
        Rules.allow(user, UserRole.LEADER);
        int size = limit == null ? 20 : Math.max(1, Math.min(limit, 200));
        return logs.findAll(PageRequest.of(0, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")))
                .getContent().stream().map(AccessLogResponse::from).toList();
    }
}
