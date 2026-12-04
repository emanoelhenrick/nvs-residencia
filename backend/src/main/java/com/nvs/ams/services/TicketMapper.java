package com.nvs.ams.services;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import org.springframework.stereotype.Component;

import com.nvs.ams.domain.models.Ticket;
import com.nvs.ams.domain.models.TicketAction;
import com.nvs.ams.domain.models.TicketComment;
import com.nvs.ams.domain.models.TicketEvidence;
import com.nvs.ams.domain.models.TicketHistory;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.ActionKind;
import com.nvs.ams.domain.models.enums.TicketKind;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.TicketActionRepository;
import com.nvs.ams.infra.repositories.TicketCommentRepository;
import com.nvs.ams.infra.repositories.TicketEvidenceRepository;
import com.nvs.ams.infra.repositories.TicketHistoryRepository;
import com.nvs.ams.infra.repositories.TicketRepository;
import com.nvs.ams.presentation.dto.response.TicketResponse;
import com.nvs.ams.presentation.dto.response.TicketResponse.Action;
import com.nvs.ams.presentation.dto.response.TicketResponse.Comment;
import com.nvs.ams.presentation.dto.response.TicketResponse.Evidence;
import com.nvs.ams.presentation.dto.response.TicketResponse.FirstResponse;
import com.nvs.ams.presentation.dto.response.TicketResponse.GroupDecision;
import com.nvs.ams.presentation.dto.response.TicketResponse.History;
import com.nvs.ams.presentation.dto.response.TicketResponse.Requester;
import com.nvs.ams.presentation.dto.response.TicketResponse.Sla;
import com.nvs.ams.presentation.dto.response.TicketResponse.Supplier;
import com.nvs.ams.services.support.Dates;

import lombok.RequiredArgsConstructor;

/** Converte chamados no formato do ITicket do frontend (com carga em lote dos filhos). */
@Component
@RequiredArgsConstructor
public class TicketMapper {

    public static final String UNASSIGNED_LABEL = "Fila N1";

    private final TicketRepository tickets;
    private final TicketCommentRepository comments;
    private final TicketEvidenceRepository evidences;
    private final TicketHistoryRepository histories;
    private final TicketActionRepository actions;
    private final SlaService slaService;
    private final Clock clock;

    /** Nome de exibição do responsável (o mesmo usado no filtro "assignee"). */
    public static String assigneeLabel(Ticket t) {
        User assignee = t.getAssignee();
        if (assignee == null) {
            // Escalado para a fila de uma equipe, ainda sem analista.
            return t.getAssignedTeam() == null ? UNASSIGNED_LABEL : "Fila " + t.getAssignedTeam().getName();
        }
        return assignee.getRole() == UserRole.SUPPLIER
                ? assignee.getSupplier() + " · Fornecedor"
                : assignee.getName();
    }

    public TicketResponse toResponse(Ticket ticket) {
        return toResponses(List.of(ticket)).get(0);
    }

    public List<TicketResponse> toResponses(List<Ticket> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(Ticket::getId).toList();
        Instant now = clock.instant();

        Map<Long, List<TicketComment>> commentsBy =
                group(comments.findByTicketIdInOrderByCreatedAtAscIdAsc(ids), c -> c.getTicket().getId());
        Map<Long, List<TicketEvidence>> evidencesBy =
                group(evidences.findByTicketIdInOrderByCreatedAtAscIdAsc(ids), e -> e.getTicket().getId());
        Map<Long, List<TicketHistory>> historyBy =
                group(histories.findByTicketIdInOrderByCreatedAtDescIdDesc(ids), h -> h.getTicket().getId());
        Map<Long, List<TicketAction>> actionsBy =
                group(actions.findByTicketIdInOrderByCreatedAtAscIdAsc(ids), a -> a.getTicket().getId());
        Map<Long, List<String>> childrenBy = new HashMap<>();
        for (Ticket child : tickets.findByParentIdIn(ids)) {
            childrenBy.computeIfAbsent(child.getParent().getId(), k -> new ArrayList<>())
                    .add(child.getProtocol());
        }

        List<TicketResponse> result = new ArrayList<>(list.size());
        for (Ticket t : list) {
            Long id = t.getId();
            List<TicketAction> ticketActions = actionsBy.getOrDefault(id, List.of());
            result.add(build(t, now,
                    commentsBy.getOrDefault(id, List.of()),
                    evidencesBy.getOrDefault(id, List.of()),
                    historyBy.getOrDefault(id, List.of()),
                    ticketActions,
                    childrenBy.getOrDefault(id, List.of())));
        }
        return result;
    }

    private TicketResponse build(Ticket t, Instant now,
                                 List<TicketComment> ticketComments,
                                 List<TicketEvidence> ticketEvidences,
                                 List<TicketHistory> ticketHistory,
                                 List<TicketAction> ticketActions,
                                 List<String> childIds) {
        User requester = t.getRequester();
        User assignee = t.getAssignee();
        User supplierUser = t.getSupplierUser();

        return new TicketResponse(
                t.getProtocol(),
                t.getKind().token(),
                t.getTitle(),
                t.getDescription(),
                t.getCategory().getName(),
                t.getErrorCode(),
                t.getImpact(),
                t.isAffectsOthers(),
                t.getScope().token(),
                t.getStatus().name(),
                t.getSeverity() == null ? null : t.getSeverity().name(),
                t.getPriority() == null ? null : t.getPriority().name(),
                t.getUrgency(),
                t.getUrgencyLevel() == null ? null : t.getUrgencyLevel().name(),
                new Requester(requester == null ? null : requester.getCode(),
                        requester == null ? "Registros de origem" : requester.getName()),
                t.getUnit().getId(),
                t.getDeviceLabel(),
                assigneeLabel(t),
                assignee == null ? null : assignee.getCode(),
                supplierUser == null ? null
                        : new Supplier(supplierUser.getSupplier(), supplierUser.getName(),
                                supplierUser.getCode()),
                Dates.iso(t.getOpenedAt()),
                ticketEvidences.stream()
                        .map(e -> new Evidence(String.valueOf(e.getId()), e.getName(), e.getSizeKb(),
                                e.getByName(), Dates.iso(e.getCreatedAt()), e.getNote(),
                                e.getKind().token()))
                        .toList(),
                ticketComments.stream()
                        .map(c -> new Comment(String.valueOf(c.getId()), c.getAuthor(),
                                Dates.iso(c.getCreatedAt()), c.getText()))
                        .toList(),
                ticketHistory.stream()
                        .map(h -> new History(String.valueOf(h.getId()), Dates.iso(h.getCreatedAt()),
                                h.getAuthor(), h.getFromLabel(), h.getToLabel(), h.getText(),
                                h.getKind().token()))
                        .toList(),
                sla(t, now),
                t.getParent() == null ? null : t.getParent().getProtocol(),
                childIds,
                latest(ticketActions, ActionKind.GROUP)
                        .map(a -> new GroupDecision(a.getText(), a.getAuthor(), Dates.iso(a.getCreatedAt()),
                                a.getCriterion() == null ? "" : a.getCriterion(),
                                a.getEvidenceNote() == null ? "" : a.getEvidenceNote()))
                        .orElse(null),
                latest(ticketActions, ActionKind.GROUP_DISMISSED).map(TicketMapper::action).orElse(null),
                latest(ticketActions, ActionKind.RESOLUTION).map(TicketMapper::action).orElse(null),
                latest(ticketActions, ActionKind.CANCELLATION).map(TicketMapper::action).orElse(null),
                latest(ticketActions, ActionKind.REOPENING).map(TicketMapper::action).orElse(null),
                Dates.iso(t.getClosedAutoAt()),
                all(ticketActions, ActionKind.REASSESSMENT),
                all(ticketActions, ActionKind.ESCALATION));
    }

    /**
     * Objeto "sla" do frontend. O frontend calcula o consumo como
     * consumedMin + (agora - runningSince); por isso enviamos o consumo já apurado
     * pelo SlaService (janelas de cobertura e pausas) e "runningSince" = instante
     * da resposta quando o relógio está correndo.
     */
    private Sla sla(Ticket t, Instant now) {
        SlaService.SlaMetrics metrics = t.getKind() == TicketKind.CHAMADO ? slaService.snapshot(t) : null;
        long consumed = metrics == null ? 0 : metrics.tmsConsumedMinutes();
        boolean running = metrics != null && t.getSlaPausedAt() == null && t.getStatus().isActive();
        boolean waiting = t.getStatus().isWaiting() && t.getSlaPausedAt() != null;
        FirstResponse firstResponse = t.getFirstResponseAt() == null ? null
                : new FirstResponse(t.getFirstResponseBy() == null ? "" : t.getFirstResponseBy(),
                        Dates.iso(t.getFirstResponseAt()),
                        t.getFirstResponseText() == null ? "" : t.getFirstResponseText());
        return new Sla(
                consumed,
                running ? Dates.iso(now) : null,
                waiting ? Dates.iso(t.getSlaPausedAt()) : null,
                waiting ? t.getPauseReason() : null,
                firstResponse,
                Dates.iso(t.getResolvedAt()),
                null,
                metrics != null && metrics.tmsBreached() ? Dates.iso(metrics.tmsDeadlineAt()) : null);
    }

    private static Optional<TicketAction> latest(List<TicketAction> actions, ActionKind kind) {
        TicketAction found = null;
        for (TicketAction a : actions) {
            if (a.getKind() == kind) {
                found = a;
            }
        }
        return Optional.ofNullable(found);
    }

    private static List<Action> all(List<TicketAction> actions, ActionKind kind) {
        return actions.stream().filter(a -> a.getKind() == kind).map(TicketMapper::action).toList();
    }

    private static Action action(TicketAction a) {
        return new Action(a.getText(), a.getAuthor(), Dates.iso(a.getCreatedAt()));
    }

    private static <T> Map<Long, List<T>> group(List<T> items, Function<T, Long> key) {
        Map<Long, List<T>> grouped = new HashMap<>();
        for (T item : items) {
            grouped.computeIfAbsent(key.apply(item), k -> new ArrayList<>()).add(item);
        }
        return grouped;
    }
}
