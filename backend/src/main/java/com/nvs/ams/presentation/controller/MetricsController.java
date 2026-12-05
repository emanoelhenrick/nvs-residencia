package com.nvs.ams.presentation.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.nvs.ams.domain.models.User;
import com.nvs.ams.presentation.dto.response.SlaReportResponse;
import com.nvs.ams.services.SlaReportingService;

import lombok.RequiredArgsConstructor;

/** Indicadores de SLA calculados no backend (HU07 / RN15). */
@RestController
@RequestMapping("/api/v1/metrics")
@RequiredArgsConstructor
public class MetricsController {

    private final SlaReportingService service;

    @GetMapping("/sla")
    public SlaReportResponse.Metrics sla(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String team,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.metrics(user.getId(), from, to, priority, team);
    }
}
