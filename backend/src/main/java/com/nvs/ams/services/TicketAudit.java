package com.nvs.ams.services;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Component;

import com.nvs.ams.domain.models.Ticket;
import com.nvs.ams.domain.models.TicketAction;
import com.nvs.ams.domain.models.TicketHistory;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.ActionKind;
import com.nvs.ams.domain.models.enums.HistoryKind;
import com.nvs.ams.infra.repositories.TicketActionRepository;
import com.nvs.ams.infra.repositories.TicketHistoryRepository;

import lombok.RequiredArgsConstructor;

/** Registro de histórico e ações auditáveis, e nomes de autor exibidos no frontend. */
@Component
@RequiredArgsConstructor
public class TicketAudit {

    private final TicketHistoryRepository histories;
    private final TicketActionRepository actions;
    private final Clock clock;

    /** Autor no histórico: "Ana Silva · USR-02518", "Marina Costa · N1"... */
    public static String authorOf(User u) {
        return switch (u.getRole()) {
            case REQUESTER -> u.getName() + " · " + u.getCode();
            case SUPPLIER -> u.getName() + " · " + u.getSupplier();
            case TRIAGE_AGENT -> u.getName() + " · N1";
            case SPECIALIST -> u.getName() + " · Especialista";
            case LEADER -> u.getName() + " · Líder";
        };
    }

    /** Autor nos comentários: o fornecedor aparece com a organização. */
    public static String commentAuthor(User u) {
        return u.getRole() == com.nvs.ams.domain.models.enums.UserRole.SUPPLIER
                ? u.getName() + " · " + u.getSupplier()
                : u.getName();
    }

    /** Solicitante, responsável e fornecedor do chamado (entradas nulas são ignoradas ao notificar). */
    public static List<User> involved(Ticket t) {
        return Arrays.asList(t.getRequester(), t.getAssignee(), t.getSupplierUser());
    }

    public void history(Ticket ticket, String author, String from, String to,
                        String text, HistoryKind kind) {
        histories.save(new TicketHistory(ticket, author, from, to, text, kind, clock.instant()));
    }

    public TicketAction action(Ticket ticket, ActionKind kind, String text, String author) {
        return actions.save(new TicketAction(ticket, kind, text, author, clock.instant()));
    }
}
