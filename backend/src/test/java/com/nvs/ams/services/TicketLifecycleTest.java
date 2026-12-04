package com.nvs.ams.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;

import com.nvs.ams.domain.models.Category;
import com.nvs.ams.domain.models.SlaViolation;
import com.nvs.ams.domain.models.Ticket;
import com.nvs.ams.domain.models.Unit;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.Severity;
import com.nvs.ams.domain.models.enums.TicketKind;
import com.nvs.ams.domain.models.enums.TicketPriority;
import com.nvs.ams.domain.models.enums.TicketStatus;
import com.nvs.ams.domain.models.enums.UrgencyLevel;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.CategoryRepository;
import com.nvs.ams.infra.repositories.DeviceRepository;
import com.nvs.ams.infra.repositories.SlaViolationRepository;
import com.nvs.ams.infra.repositories.TeamRepository;
import com.nvs.ams.infra.repositories.TicketCommentRepository;
import com.nvs.ams.infra.repositories.TicketEvidenceRepository;
import com.nvs.ams.infra.repositories.TicketRepository;
import com.nvs.ams.infra.repositories.UnitRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.dto.request.PriorityRequest;
import com.nvs.ams.presentation.dto.request.TextRequest;
import com.nvs.ams.presentation.exception.ApiException;

/** Regras do ciclo de vida: cancelamento, encerramento com SLA violado e prioridade pela matriz. */
class TicketLifecycleTest {

    private static final Instant NOW = Instant.parse("2026-10-09T15:00:00Z");

    @Mock private TicketRepository tickets;
    @Mock private CategoryRepository categories;
    @Mock private UnitRepository units;
    @Mock private UserRepository users;
    @Mock private DeviceRepository devices;
    @Mock private TicketCommentRepository comments;
    @Mock private TicketEvidenceRepository evidences;
    @Mock private TicketAudit audit;
    @Mock private TicketMapper mapper;
    @Mock private NotificationService notifications;
    @Mock private SlaService slaService;
    @Mock private ConfigService config;
    @Mock private OutbreakService outbreaks;
    @Mock private SlaViolationRepository violations;
    @Mock private TeamRepository teams;
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private TicketService service;

    private User leader;
    private Ticket ticket;

    @BeforeEach
    void setUp() throws Exception {
        MockitoAnnotations.openMocks(this);
        // Mesma ordem dos campos final de TicketService (@RequiredArgsConstructor).
        service = new TicketService(tickets, categories, units, users, devices, comments, evidences,
                audit, mapper, notifications, slaService, config, outbreaks, violations, teams, clock);

        leader = new User();
        leader.setId(9L);
        leader.setName("Paula");
        leader.setRole(UserRole.LEADER);
        when(users.findById(9L)).thenReturn(Optional.of(leader));

        Unit unit = new Unit();
        unit.setId("Loja 042");
        Category category = new Category();
        category.setName("Pagamentos");
        ticket = new Ticket();
        ticket.setId(1L);
        ticket.setProtocol("NX-2026-000001");
        ticket.setKind(TicketKind.CHAMADO);
        ticket.setUnit(unit);
        ticket.setCategory(category);
        ticket.setOpenedAt(NOW.minusSeconds(4 * 3600));
        ticket.setPriority(TicketPriority.P1);
        when(tickets.findByProtocol("NX-2026-000001")).thenReturn(Optional.of(ticket));
    }

    private static int status(ApiException e) {
        return e.getStatus().value();
    }

    @Test
    void cancellationIsRejectedOnceAttendanceStarted() {
        ticket.setStatus(TicketStatus.IN_PROGRESS);

        ApiException e = assertThrows(ApiException.class, () ->
                service.cancel(9L, "NX-2026-000001", new TextRequest("Chamado duplicado de outro")));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY.value(), status(e));
        assertEquals(TicketStatus.IN_PROGRESS, ticket.getStatus());
    }

    @Test
    void cancellationIsAllowedDuringTriage() {
        ticket.setStatus(TicketStatus.IN_TRIAGE);

        service.cancel(9L, "NX-2026-000001", new TextRequest("Chamado duplicado de outro"));

        assertEquals(TicketStatus.CANCELLED, ticket.getStatus());
    }

    @Test
    void closingWithBreachedSlaRequiresJustification() {
        ticket.setStatus(TicketStatus.RESOLVED);
        when(slaService.snapshot(ticket)).thenReturn(breachedTms());

        assertThrows(ApiException.class, () -> service.close(9L, "NX-2026-000001", new TextRequest("")));
        assertEquals(TicketStatus.RESOLVED, ticket.getStatus());
    }

    @Test
    void closingWithJustificationRecordsTheViolation() {
        ticket.setStatus(TicketStatus.RESOLVED);
        when(slaService.snapshot(ticket)).thenReturn(breachedTms());

        service.close(9L, "NX-2026-000001", new TextRequest("Dependência do gateway de pagamento"));

        assertEquals(TicketStatus.CLOSED, ticket.getStatus());
        verify(violations, times(1)).save(any(SlaViolation.class));
    }

    @Test
    void closingIsOnlyForResolvedTickets() {
        ticket.setStatus(TicketStatus.IN_PROGRESS);

        assertThrows(ApiException.class, () -> service.close(9L, "NX-2026-000001", null));
        verify(violations, never()).save(any());
    }

    @Test
    void priorityComesFromTheMatrixNotFromTheClient() {
        ticket.setStatus(TicketStatus.IN_PROGRESS);
        ticket.setPriority(TicketPriority.P3);
        when(config.priorityFor(Severity.S2, UrgencyLevel.HIGH)).thenReturn(TicketPriority.P1);

        service.updatePriority(9L, "NX-2026-000001",
                new PriorityRequest("S2", "alta", "Loja inteira parada sem pagamento"));

        assertEquals(TicketPriority.P1, ticket.getPriority());
        assertEquals(UrgencyLevel.HIGH, ticket.getUrgencyLevel());
    }

    @Test
    void priorityChangeRequiresJustification() {
        ticket.setStatus(TicketStatus.IN_PROGRESS);

        assertThrows(ApiException.class, () -> service.updatePriority(9L, "NX-2026-000001",
                new PriorityRequest("S2", "alta", "curta")));
    }

    private SlaService.SlaMetrics breachedTms() {
        Instant deadline = NOW.minusSeconds(3600);
        return new SlaService.SlaMetrics(TicketPriority.P1, 15, 120, deadline, deadline,
                10, 180, false, true, false, false);
    }
}
