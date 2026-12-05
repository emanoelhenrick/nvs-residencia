package com.nvs.ams.presentation.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nvs.ams.domain.models.User;
import com.nvs.ams.presentation.dto.ConfigDtos;
import com.nvs.ams.services.ConfigService;

import lombok.RequiredArgsConstructor;

/** Regras configuráveis. Leitura: qualquer usuário autenticado. Alteração: líder. */
@RestController
@RequestMapping("/api/v1/config")
@RequiredArgsConstructor
public class ConfigController {

    private final ConfigService service;

    @GetMapping("/priority-matrix")
    public ConfigDtos.PriorityMatrix getMatrix(@AuthenticationPrincipal User user) {
        return service.getMatrix(user.getId());
    }

    @PutMapping("/priority-matrix")
    public ConfigDtos.PriorityMatrix updateMatrix(@AuthenticationPrincipal User user,
                                                  @RequestBody ConfigDtos.PriorityMatrix body) {
        return service.updateMatrix(user.getId(), body);
    }

    @GetMapping("/sla-policies")
    public ConfigDtos.SlaPolicies getSlaPolicies(@AuthenticationPrincipal User user) {
        return service.getSlaPolicies(user.getId());
    }

    @PutMapping("/sla-policies")
    public ConfigDtos.SlaPolicies updateSlaPolicies(@AuthenticationPrincipal User user,
                                                    @RequestBody ConfigDtos.SlaPolicies body) {
        return service.updateSlaPolicies(user.getId(), body);
    }

    @GetMapping("/outbreak")
    public ConfigDtos.Outbreak getOutbreak(@AuthenticationPrincipal User user) {
        return service.getOutbreak(user.getId());
    }

    @PutMapping("/outbreak")
    public ConfigDtos.Outbreak updateOutbreak(@AuthenticationPrincipal User user,
                                              @RequestBody ConfigDtos.Outbreak body) {
        return service.updateOutbreak(user.getId(), body);
    }
}
