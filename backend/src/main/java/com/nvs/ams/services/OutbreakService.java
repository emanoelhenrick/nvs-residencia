package com.nvs.ams.services;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nvs.ams.domain.models.Ticket;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.TicketKind;
import com.nvs.ams.domain.models.enums.TicketStatus;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.TicketRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.dto.response.OutbreakSuggestionResponse;
import com.nvs.ams.presentation.exception.ApiException;

import lombok.RequiredArgsConstructor;

import static com.nvs.ams.services.support.Rules.allow;
import static com.nvs.ams.services.support.Rules.text;

/**
 * Detecção de surto (RN05): N ou mais chamados da mesma categoria e unidade abertos dentro
 * de uma janela de M minutos (padrão 3 em 15, configurável em /config/outbreak).
 * O agrupamento continua dependendo de confirmação humana (POST /tickets/{id}/children).
 */
@Service
@RequiredArgsConstructor
public class OutbreakService {

    private static final Set<UserRole> TRIAGE_ROLES = Set.of(UserRole.TRIAGE_AGENT, UserRole.LEADER);

    private final TicketRepository tickets;
    private final UserRepository users;
    private final ConfigService config;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public OutbreakSuggestionResponse suggest(Long userId, String protocol) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Usuário não encontrado."));
        allow(user, TRIAGE_ROLES);
        Ticket ticket = tickets.findByProtocol(text(protocol))
                .filter(t -> TicketService.visibleTo(user, t))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Chamado não encontrado."));

        ConfigService.OutbreakRule rule = config.outbreakRule();
        List<Ticket> cluster = ticket.getKind() == TicketKind.CHAMADO && ticket.getParent() == null
                ? cluster(ticket, rule) : List.of();
        boolean outbreak = cluster.size() >= rule.minTickets();
        return new OutbreakSuggestionResponse(outbreak, rule.minTickets(), rule.windowMinutes(),
                ticket.getCategory().getName(), ticket.getUnit().getId(),
                outbreak ? cluster.stream().map(Ticket::getProtocol).toList() : List.of());
    }

    /**
     * Chamado na abertura: avisa a triagem quando o novo chamado faz o grupo atingir exatamente
     * o mínimo configurado (evita repetir o alerta a cada novo chamado do mesmo surto).
     */
    @Transactional
    public void alertIfOutbreakStarted(Ticket created, User author) {
        ConfigService.OutbreakRule rule = config.outbreakRule();
        List<Ticket> cluster = cluster(created, rule);
        if (cluster.size() != rule.minTickets()) {
            return;
        }
        notifications.send(notifications.activeWithRole(UserRole.TRIAGE_AGENT),
                "Suspeita de incidente em massa",
                cluster.size() + " chamados de " + created.getCategory().getName() + " em "
                        + created.getUnit().getId() + " em até " + rule.windowMinutes() + " min: "
                        + String.join(", ", cluster.stream().map(Ticket::getProtocol).toList()) + ".",
                created.getProtocol(), author);
    }

    private List<Ticket> cluster(Ticket ticket, ConfigService.OutbreakRule rule) {
        Duration window = rule.window();
        List<Ticket> candidates = tickets.findByCategoryIdAndUnitIdAndKindAndOpenedAtBetween(
                        ticket.getCategory().getId(), ticket.getUnit().getId(), TicketKind.CHAMADO,
                        ticket.getOpenedAt().minus(window), ticket.getOpenedAt().plus(window))
                .stream()
                .filter(t -> t.getParent() == null)
                .filter(t -> t.getStatus() != TicketStatus.CANCELLED && t.getStatus() != TicketStatus.CLOSED)
                .toList();
        return largestCluster(candidates, ticket, window);
    }

    /**
     * Maior grupo de chamados que contém {@code target} e cabe numa janela de {@code window}
     * (diferença entre o primeiro e o último ≤ janela). Resultado ordenado por abertura.
     */
    static List<Ticket> largestCluster(List<Ticket> candidates, Ticket target, Duration window) {
        List<Ticket> sorted = new ArrayList<>(candidates);
        if (sorted.stream().noneMatch(t -> t == target
                || (t.getId() != null && t.getId().equals(target.getId())))) {
            sorted.add(target);
        }
        sorted.sort(Comparator.comparing(Ticket::getOpenedAt));
        List<Ticket> best = List.of(target);
        for (int i = 0; i < sorted.size(); i++) {
            Instant start = sorted.get(i).getOpenedAt();
            if (start.isAfter(target.getOpenedAt())) {
                break;
            }
            Instant end = start.plus(window);
            if (target.getOpenedAt().isAfter(end)) {
                continue;
            }
            List<Ticket> group = new ArrayList<>();
            for (int j = i; j < sorted.size() && !sorted.get(j).getOpenedAt().isAfter(end); j++) {
                group.add(sorted.get(j));
            }
            if (group.size() > best.size()) {
                best = group;
            }
        }
        return best;
    }
}
