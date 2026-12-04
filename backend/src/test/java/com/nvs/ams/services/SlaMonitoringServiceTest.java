package com.nvs.ams.services;

import com.nvs.ams.domain.models.Ticket;
import com.nvs.ams.domain.models.TicketComment;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.HistoryKind;
import com.nvs.ams.domain.models.enums.TicketStatus;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.SlaViolationRepository;
import com.nvs.ams.infra.repositories.TicketCommentRepository;
import com.nvs.ams.infra.repositories.TicketRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SlaMonitoringServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-12T00:00:00Z");

    private final TicketRepository tickets = mock(TicketRepository.class);
    private final TicketCommentRepository comments = mock(TicketCommentRepository.class);
    private final TicketAudit audit = mock(TicketAudit.class);
    private final SlaViolationRepository violations = mock(SlaViolationRepository.class);
    private final NotificationService notifications = mock(NotificationService.class);

    private SlaMonitoringService service() {
        return new SlaMonitoringService(tickets, comments, audit, violations, notifications,
                new SlaService(Clock.fixed(NOW, ZoneOffset.UTC), "America/Recife", ""),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private Ticket resolvedTicket(Instant resolvedAt) {
        Ticket ticket = new Ticket();
        ticket.setStatus(TicketStatus.RESOLVED);
        ticket.setResolvedAt(resolvedAt);
        return ticket;
    }

    @Test
    void closesResolvedTicketAfterFortyEightHoursWithoutRequesterReply() {
        Ticket ticket = resolvedTicket(NOW.minusSeconds(48 * 60 * 60));
        when(tickets.findByKindAndStatusIn(any(), any())).thenReturn(List.of(ticket));

        service().monitor();

        assertEquals(TicketStatus.CLOSED, ticket.getStatus());
        assertEquals(NOW, ticket.getClosedAutoAt());
        verify(audit).history(eq(ticket), eq("Sistema"), eq("Resolvido"), eq("Fechado"),
                any(), eq(HistoryKind.CLOSE));
    }

    @Test
    void doesNotCloseResolvedTicketBeforeFortyEightHours() {
        Ticket ticket = resolvedTicket(NOW.minusSeconds(48 * 60 * 60 - 1));
        when(tickets.findByKindAndStatusIn(any(), any())).thenReturn(List.of(ticket));

        service().monitor();

        assertEquals(TicketStatus.RESOLVED, ticket.getStatus());
        verifyNoInteractions(audit);
    }

    @Test
    void doesNotCloseWhenRequesterRepliedAfterResolution() {
        Instant resolvedAt = NOW.minusSeconds(49 * 60 * 60);
        Ticket ticket = resolvedTicket(resolvedAt);
        User requester = new User();
        requester.setRole(UserRole.REQUESTER);
        TicketComment reply = new TicketComment(ticket, "Ana", requester, "Continua", NOW.minusSeconds(3600));
        when(tickets.findByKindAndStatusIn(any(), any())).thenReturn(List.of(ticket));
        when(comments.findByTicketIdAndCreatedAtAfter(any(), eq(resolvedAt))).thenReturn(List.of(reply));

        service().monitor();

        assertEquals(TicketStatus.RESOLVED, ticket.getStatus());
        assertNotNull(ticket.getResolvedAt());
        verifyNoInteractions(audit);
    }
}
