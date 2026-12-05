package com.nvs.ams.presentation.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.nvs.ams.domain.models.User;
import com.nvs.ams.presentation.dto.response.AccessLogResponse;
import com.nvs.ams.services.AccessLogService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/access-logs")
@RequiredArgsConstructor
public class AccessLogsController {

    private final AccessLogService service;

    @GetMapping
    public List<AccessLogResponse> list(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer limit) {
        return service.list(user.getId(), limit);
    }
}
