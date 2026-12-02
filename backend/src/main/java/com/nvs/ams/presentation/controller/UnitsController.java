package com.nvs.ams.presentation.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nvs.ams.domain.models.User;
import com.nvs.ams.presentation.dto.request.UnitRequest;
import com.nvs.ams.presentation.dto.response.UnitResponse;
import com.nvs.ams.services.UnitsService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/units")
@RequiredArgsConstructor
public class UnitsController {

    private final UnitsService service;

    @PostMapping
    public ResponseEntity<UnitResponse> create(
            @AuthenticationPrincipal User user,
            @RequestBody UnitRequest body) {
        UnitResponse created = service.create(user.getId(), body);
        return ResponseEntity.created(URI.create("/api/v1/units/" + created.id().replace(" ", "%20")))
                .body(created);
    }

    @GetMapping // Lista todas as unidades (pública: usada na tela de cadastro)
    public List<UnitResponse> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public UnitResponse get(@PathVariable String id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    public UnitResponse update(
            @AuthenticationPrincipal User user,
            @PathVariable String id,
            @RequestBody UnitRequest body) {
        return service.update(user.getId(), id, body);
    }

    @DeleteMapping("/{id}") // Remove a unidade e devolve o registro removido
    public UnitResponse delete(
            @AuthenticationPrincipal User user,
            @PathVariable String id) {
        return service.delete(user.getId(), id);
    }
}
