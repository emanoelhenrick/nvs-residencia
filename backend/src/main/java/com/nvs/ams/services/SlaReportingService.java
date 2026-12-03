package com.nvs.ams.services;

import com.nvs.ams.domain.models.Ticket;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.TicketKind;
import com.nvs.ams.domain.models.enums.TicketPriority;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.SlaViolationRepository;
import com.nvs.ams.infra.repositories.TicketRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.dto.response.SlaReportResponse;
import com.nvs.ams.presentation.dto.response.SlaViolationResponse;
import com.nvs.ams.presentation.exception.ApiException;
import com.nvs.ams.services.support.Roles;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Indicadores de SLA (RN15), calculados no backend a partir dos chamados e dos relógios de SLA
 * (uma única fonte e uma única fórmula para todos os relatórios).
 */
@Service
public class SlaReportingService {

    private static final String UNASSIGNED = "UNASSIGNED";
    private static final int DEFAULT_PERIOD_DAYS = 30;

    private final UserRepository users;
    private final TicketRepository tickets;
    private final SlaViolationRepository violations;
    private final SlaService slaService;
    private final Clock clock;

    public SlaReportingService(UserRepository users, TicketRepository tickets,
                               SlaViolationRepository violations,
                               SlaService slaService, Clock clock) {
        this.users = users;
        this.tickets = tickets;
        this.violations = violations;
        this.slaService = slaService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public SlaReportResponse report(Long userId, LocalDate from, LocalDate to) {
        requireSupportUser(userId);
        validateRange(from, to);
        Instant start = from.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Totals totals = aggregate(tickets.findByOpenedAtGreaterThanEqualAndOpenedAtLessThan(start, end),
                null, null);
        return new SlaReportResponse(from, to, toResponse("priority", totals.byPriority),
                toResponse("team", totals.byTeam));
    }

    /**
     * GET /metrics/sla. Todos os filtros são opcionais e combináveis. Sem período, usa os
     * últimos 30 dias. "team" aceita o id ou o nome da equipe (ou UNASSIGNED).
     */
    @Transactional(readOnly = true)
    public SlaReportResponse.Metrics metrics(Long userId, LocalDate from, LocalDate to,
                                             String priority, String team) {
        User user = findUser(userId);
        if (!Roles.isStaff(user.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Seu perfil não permite esta ação.");
        }
        ZoneId zone = slaService.zone();
        LocalDate end = to != null ? to : LocalDate.now(clock.withZone(zone));
        LocalDate start = from != null ? from : end.minusDays(DEFAULT_PERIOD_DAYS - 1L);
        validateRange(start, end);

        TicketPriority priorityFilter = null;
        if (priority != null && !priority.isBlank()) {
            try {
                priorityFilter = TicketPriority.valueOf(priority.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Prioridade inválida: use P1, P2, P3 ou P4.");
            }
        }
        String teamFilter = team == null || team.isBlank() ? null : team.trim();

        Totals totals = aggregate(tickets.findByOpenedAtGreaterThanEqualAndOpenedAtLessThan(
                        start.atStartOfDay(zone).toInstant(), end.plusDays(1).atStartOfDay(zone).toInstant()),
                priorityFilter, teamFilter);
        return new SlaReportResponse.Metrics(start, end,
                priorityFilter == null ? null : priorityFilter.name(), teamFilter,
                metricsOf("overall", "ALL", totals.overall),
                toResponse("priority", totals.byPriority),
                toResponse("team", totals.byTeam));
    }

    @Transactional(readOnly = true)
    public List<SlaViolationResponse> violations(Long userId,
                                                 LocalDate from, LocalDate to) {
        requireSupportUser(userId);
        validateRange(from, to);
        Instant start = from.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        return violations
                .findByDetectedAtGreaterThanEqualAndDetectedAtLessThanOrderByDetectedAtDesc(
                        start, end)
                .stream().map(SlaViolationResponse::from).toList();
    }

    private Totals aggregate(List<Ticket> periodTickets, TicketPriority priorityFilter, String teamFilter) {
        Totals totals = new Totals();
        for (Ticket ticket : periodTickets) {
            if (ticket.getKind() != TicketKind.CHAMADO) {
                continue;
            }
            SlaService.SlaMetrics metrics = slaService.snapshot(ticket);
            if (metrics == null) {
                continue;
            }
            if (priorityFilter != null && metrics.priority() != priorityFilter) {
                continue;
            }
            String teamName = ticket.getAssignedTeam() == null ? UNASSIGNED : ticket.getAssignedTeam().getName();
            if (teamFilter != null && !matchesTeam(ticket, teamName, teamFilter)) {
                continue;
            }
            add(totals.overall, ticket, metrics);
            add(totals.byPriority.computeIfAbsent(metrics.priority().name(), k -> new MutableMetrics()),
                    ticket, metrics);
            add(totals.byTeam.computeIfAbsent(teamName, k -> new MutableMetrics()), ticket, metrics);
        }
        return totals;
    }

    private static boolean matchesTeam(Ticket ticket, String teamName, String filter) {
        if (teamName.equalsIgnoreCase(filter)) {
            return true;
        }
        return ticket.getAssignedTeam() != null
                && String.valueOf(ticket.getAssignedTeam().getId()).equals(filter);
    }

    private void add(MutableMetrics value, Ticket ticket, SlaService.SlaMetrics metrics) {
        value.ticketCount++;
        boolean tmrMeasured = ticket.getFirstResponseAt() != null || metrics.tmrBreached();
        if (tmrMeasured) {
            value.tmrMeasuredCount++;
            if (metrics.tmrBreached()) {
                value.tmrViolationCount++;
            } else {
                value.tmrCompliantCount++;
            }
        }
        if (ticket.getFirstResponseAt() != null) {
            value.tmrTimedCount++;
            value.tmrMinutesSum += metrics.tmrConsumedMinutes();
        }
        boolean tmsMeasured = ticket.getResolvedAt() != null || metrics.tmsBreached();
        if (tmsMeasured) {
            value.tmsMeasuredCount++;
            if (metrics.tmsBreached()) {
                value.tmsViolationCount++;
            } else {
                value.tmsCompliantCount++;
            }
        }
        if (ticket.getResolvedAt() != null) {
            value.tmsTimedCount++;
            value.tmsMinutesSum += metrics.tmsConsumedMinutes();
        }
    }

    private List<SlaReportResponse.DimensionMetrics> toResponse(
            String dimension, Map<String, MutableMetrics> values) {
        return values.entrySet().stream()
                .map(entry -> metricsOf(dimension, entry.getKey(), entry.getValue()))
                .toList();
    }

    private SlaReportResponse.DimensionMetrics metricsOf(String dimension, String key, MutableMetrics m) {
        return new SlaReportResponse.DimensionMetrics(
                dimension, key, m.ticketCount,
                m.tmrMeasuredCount, m.tmrCompliantCount,
                m.tmrViolationCount, percent(m.tmrCompliantCount, m.tmrMeasuredCount),
                m.tmsMeasuredCount, m.tmsCompliantCount,
                m.tmsViolationCount, percent(m.tmsCompliantCount, m.tmsMeasuredCount),
                average(m.tmrMinutesSum, m.tmrTimedCount),
                average(m.tmsMinutesSum, m.tmsTimedCount));
    }

    private double percent(long compliant, long measured) {
        return measured == 0 ? 0 : Math.round(compliant * 10000.0 / measured) / 100.0;
    }

    private Double average(long sum, long count) {
        return count == 0 ? null : Math.round(sum * 10.0 / count) / 10.0;
    }

    private User findUser(Long userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "Usuário não encontrado"));
    }

    private void requireSupportUser(Long userId) {
        User user = findUser(userId);
        if (user.getRole() == UserRole.REQUESTER) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Somente a equipe de suporte pode consultar relatórios de SLA");
        }
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Informe um período válido com data inicial e final");
        }
    }

    private static class Totals {
        private final MutableMetrics overall = new MutableMetrics();
        private final Map<String, MutableMetrics> byPriority = new TreeMap<>();
        private final Map<String, MutableMetrics> byTeam = new TreeMap<>();
    }

    private static class MutableMetrics {
        private long ticketCount;
        private long tmrMeasuredCount;
        private long tmrCompliantCount;
        private long tmrViolationCount;
        private long tmsMeasuredCount;
        private long tmsCompliantCount;
        private long tmsViolationCount;
        private long tmrTimedCount;
        private long tmrMinutesSum;
        private long tmsTimedCount;
        private long tmsMinutesSum;
    }
}
