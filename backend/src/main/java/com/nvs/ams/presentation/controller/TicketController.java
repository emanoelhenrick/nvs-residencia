package com.nvs.ams.presentation.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.nvs.ams.domain.models.User;
import com.nvs.ams.presentation.dto.request.CommentRequest;
import com.nvs.ams.presentation.dto.request.CreateTicketRequest;
import com.nvs.ams.presentation.dto.request.EvidenceRequest;
import com.nvs.ams.presentation.dto.request.TextRequest;
import com.nvs.ams.presentation.dto.request.TriageRequest;
import com.nvs.ams.presentation.dto.request.WaitRequest;
import com.nvs.ams.presentation.dto.response.TicketResponse;
import com.nvs.ams.services.TicketQuery;
import com.nvs.ams.services.TicketService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService service;

    // ── consulta (o escopo de visão já é filtrado pelo perfil) ──

    @GetMapping
    public List<TicketResponse> list(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String unitId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String assignee,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String kind,
            @RequestParam(required = false) String parentId) {
        return service.list(user.getId(), new TicketQuery(
                search, unitId, status, priority, assignee, category, from, to, kind, parentId));
    }

    @GetMapping("/{id}")
    public TicketResponse get(@AuthenticationPrincipal User user, @PathVariable String id) {
        return service.get(user.getId(), id);
    }

    // ── abertura ──

    @PostMapping
    public ResponseEntity<TicketResponse> create(
            @RequestHeader(value = "X-Device-Id", required = false) Long deviceId,
            @AuthenticationPrincipal User user,
            @RequestBody CreateTicketRequest body) {
        TicketResponse created = service.create(user.getId(), deviceId, body);
        return ResponseEntity.created(URI.create("/api/v1/tickets/" + created.id())).body(created);
    }

    // ── ações ──

    @PostMapping("/{id}/start-triage")
    public TicketResponse startTriage(@AuthenticationPrincipal User user, @PathVariable String id) {
        return service.startTriage(user.getId(), id);
    }

    @PostMapping("/{id}/triage")
    public TicketResponse triage(@AuthenticationPrincipal User user, @PathVariable String id,
                                 @RequestBody TriageRequest body) {
        return service.triage(user.getId(), id, body);
    }

    @PostMapping("/{id}/comments")
    public TicketResponse comment(@AuthenticationPrincipal User user, @PathVariable String id,
                                  @RequestBody CommentRequest body) {
        return service.comment(user.getId(), id, body);
    }

    @PostMapping("/{id}/evidences")
    public TicketResponse attachEvidence(@AuthenticationPrincipal User user, @PathVariable String id,
                                         @RequestBody EvidenceRequest body) {
        return service.attachEvidence(user.getId(), id, body);
    }

    @PostMapping("/{id}/wait")
    public TicketResponse waitFor(@AuthenticationPrincipal User user, @PathVariable String id,
                                  @RequestBody WaitRequest body) {
        return service.waitFor(user.getId(), id, body);
    }

    @PostMapping("/{id}/resume")
    public TicketResponse resume(@AuthenticationPrincipal User user, @PathVariable String id,
                                 @RequestBody TextRequest body) {
        return service.resume(user.getId(), id, body);
    }

    @PostMapping("/{id}/send-info")
    public TicketResponse sendInfo(@AuthenticationPrincipal User user, @PathVariable String id,
                                   @RequestBody CommentRequest body) {
        return service.sendInfo(user.getId(), id, body);
    }

    @PostMapping("/{id}/resolve")
    public TicketResponse resolve(@AuthenticationPrincipal User user, @PathVariable String id,
                                  @RequestBody TextRequest body) {
        return service.resolve(user.getId(), id, body);
    }

    @PostMapping("/{id}/cancel")
    public TicketResponse cancel(@AuthenticationPrincipal User user, @PathVariable String id,
                                 @RequestBody TextRequest body) {
        return service.cancel(user.getId(), id, body);
    }

    @PostMapping("/{id}/reopen")
    public TicketResponse reopen(@AuthenticationPrincipal User user, @PathVariable String id,
                                 @RequestBody TextRequest body) {
        return service.reopen(user.getId(), id, body);
    }

    @PostMapping("/{id}/continue")
    public TicketResponse continueAttendance(@AuthenticationPrincipal User user, @PathVariable String id) {
        return service.continueAttendance(user.getId(), id);
    }

    @PostMapping("/{id}/reassess")
    public TicketResponse reassess(@AuthenticationPrincipal User user, @PathVariable String id,
                                   @RequestBody TextRequest body) {
        return service.reassess(user.getId(), id, body);
    }

    @PostMapping("/{id}/escalate")
    public TicketResponse escalate(@AuthenticationPrincipal User user, @PathVariable String id,
                                   @RequestBody TextRequest body) {
        return service.escalate(user.getId(), id, body);
    }
}
