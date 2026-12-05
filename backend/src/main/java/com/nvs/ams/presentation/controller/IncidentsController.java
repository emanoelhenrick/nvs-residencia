package com.nvs.ams.presentation.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nvs.ams.domain.models.User;
import com.nvs.ams.presentation.dto.request.DiscardIncidentRequest;
import com.nvs.ams.presentation.dto.request.LinkIncidentRequest;
import com.nvs.ams.presentation.dto.response.IncidentLinkResponse;
import com.nvs.ams.services.IncidentService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/incidents")
@RequiredArgsConstructor
public class IncidentsController {

    private final IncidentService service;

    @PostMapping("/link")
    public IncidentLinkResponse link(@AuthenticationPrincipal User user,
                                     @RequestBody LinkIncidentRequest body) {
        return service.link(user.getId(), body);
    }

    @PostMapping("/discard")
    public ResponseEntity<Void> discard(@AuthenticationPrincipal User user,
                                        @RequestBody DiscardIncidentRequest body) {
        service.discard(user.getId(), body);
        return ResponseEntity.noContent().build();
    }
}
