package com.nvs.ams.services;

import com.nvs.ams.domain.models.SlaViolation;
import com.nvs.ams.domain.models.Ticket;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.HistoryKind;
import com.nvs.ams.domain.models.enums.SlaMetric;
import com.nvs.ams.domain.models.enums.TicketKind;
import com.nvs.ams.domain.models.enums.TicketStatus;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.SlaViolationRepository;
import com.nvs.ams.infra.repositories.TicketCommentRepository;
import com.nvs.ams.infra.repositories.TicketRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class SlaMonitoringService {

    private static final Duration AUTO_CLOSE_AFTER = Duration.ofHours(48);
    private static final String SYSTEM = "Sistema";
    static final java.util.Set<TicketStatus> MONITORED = java.util.EnumSet.of(
            TicketStatus.OPEN, TicketStatus.IN_TRIAGE, TicketStatus.IN_PROGRESS,
            TicketStatus.WAITING_REQUESTER, TicketStatus.WAITING_THIRD_PARTY,
            TicketStatus.REOPENED, TicketStatus.RESOLVED);

    private final TicketRepository tickets;
    private final TicketCommentRepository comments;
    private final TicketAudit audit;
    private final SlaViolationRepository violations;
    private final NotificationService notifications;
    private final SlaService slaService;
    private final Clock clock;

    public SlaMonitoringService(TicketRepository tickets,
                                TicketCommentRepository comments,
                                TicketAudit audit,
                                SlaViolationRepository violations,
                                NotificationService notifications,
                                SlaService slaService,
                                Clock clock) {
        this.tickets = tickets;
        this.comments = comments;
        this.audit = audit;
        this.violations = violations;
        this.notifications = notifications;
        this.slaService = slaService;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${nvs.sla.monitor-interval-ms:60000}")
    @Transactional
    public void monitor() {
        Instant now = clock.instant();
        // Só chamados que ainda podem gerar alerta, violação ou fechamento automático
        // (fechados e cancelados ficam de fora, evitando ler a base inteira a cada minuto).
        for (Ticket ticket : tickets.findByKindAndStatusIn(TicketKind.CHAMADO, MONITORED)) {
            if (ticket.getKind() != TicketKind.CHAMADO) {
                continue;
            }
            closeResolvedTicketIfDue(ticket, now);
            if (ticket.getStatus() == TicketStatus.CANCELLED) {
                continue;
            }
            SlaService.SlaMetrics metrics = slaService.snapshot(ticket);
            if (metrics == null) {
                continue;
            }
            recordAlerts(ticket, metrics);
            recordViolation(ticket, SlaMetric.TMR, metrics.tmrDeadlineAt(),
                    metrics.tmrBreached(), now);
            recordViolation(ticket, SlaMetric.TMS, metrics.tmsDeadlineAt(),
                    metrics.tmsBreached(), now);
        }
    }

    private void closeResolvedTicketIfDue(Ticket ticket, Instant now) {
        Instant resolvedAt = ticket.getResolvedAt();
        if (ticket.getStatus() != TicketStatus.RESOLVED || resolvedAt == null
                || now.isBefore(resolvedAt.plus(AUTO_CLOSE_AFTER))) {
            return;
        }
        boolean hasRequesterResponse = comments
                .findByTicketIdAndCreatedAtAfter(ticket.getId(), resolvedAt)
                .stream()
                .anyMatch(comment -> comment.getAuthorUser() != null
                        && comment.getAuthorUser().getRole() == UserRole.REQUESTER);
        if (hasRequesterResponse) {
            return;
        }
        ticket.setStatus(TicketStatus.CLOSED);
        ticket.setClosedAutoAt(now);
        audit.history(ticket, SYSTEM, TicketStatus.RESOLVED.label(), TicketStatus.CLOSED.label(),
                "Fechamento automático: mais de 48h sem manifestação após a resolução.",
                HistoryKind.CLOSE);
    }

    private void recordAlerts(Ticket ticket, SlaService.SlaMetrics metrics) {
        if (!ticket.getStatus().isActive()) {
            return;
        }
        if (metrics.tmrWarningDue() && !ticket.isTmrAlertSent()) {
            alert(ticket, "tempo de primeira resposta (TMR)");
            ticket.setTmrAlertSent(true);
        }
        if (metrics.tmsWarningDue() && !ticket.isTmsAlertSent()) {
            alert(ticket, "tempo de solução (TMS)");
            ticket.setTmsAlertSent(true);
        }
    }

    private void alert(Ticket ticket, String metricLabel) {
        String label = ticket.getStatus().label();
        String text = "Alerta de SLA: 80% do " + metricLabel + " consumido.";
        audit.history(ticket, SYSTEM, label, label, text, HistoryKind.SLA);

        List<User> recipients = new ArrayList<>(notifications.activeWithRole(UserRole.LEADER));
        recipients.add(ticket.getAssignee());
        notifications.send(recipients, "Alerta de SLA", ticket.getProtocol() + ": " + text,
                ticket.getProtocol(), null);
    }

    private void recordViolation(Ticket ticket, SlaMetric metric, Instant deadlineAt,
                                boolean breached, Instant detectedAt) {
        if (breached && !violations.existsByTicketIdAndMetricAndDeadlineAt(
                ticket.getId(), metric, deadlineAt)) {
            violations.save(new SlaViolation(ticket, metric, deadlineAt, detectedAt));
        }
    }
}
