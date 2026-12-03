package com.nvs.ams.presentation.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nvs.ams.domain.models.User;
import com.nvs.ams.presentation.dto.response.TicketResponse;
import com.nvs.ams.presentation.dto.response.UnitResponse;
import com.nvs.ams.services.CatalogService;
import com.nvs.ams.services.TicketService;
import com.nvs.ams.services.UnitsService;

import lombok.RequiredArgsConstructor;

/** Sessão, cadastros de apoio e fila de triagem. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogService catalog;
    private final UnitsService units;
    private final TicketService tickets;

    @GetMapping("/me")
    public CatalogService.MeResponse me(@AuthenticationPrincipal User user) {
        return catalog.me(user.getId());
    }

    /** Lojas e CDs (mesmo conteúdo de /units, com o nome usado na especificação). */
    @GetMapping("/stores")
    public List<UnitResponse> stores() {
        return units.list();
    }

    @GetMapping("/categories")
    public List<CatalogService.CategoryItem> categories() {
        return catalog.categories();
    }

    @GetMapping("/teams")
    public List<CatalogService.TeamItem> teams() {
        return catalog.teams();
    }

    @GetMapping("/triage/queue")
    public List<TicketResponse> triageQueue(@AuthenticationPrincipal User user) {
        return tickets.triageQueue(user.getId());
    }
}
