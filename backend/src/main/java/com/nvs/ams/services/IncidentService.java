package com.nvs.ams.services;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nvs.ams.domain.models.Ticket;
import com.nvs.ams.domain.models.TicketAction;
import com.nvs.ams.domain.models.TicketEvidence;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.ActionKind;
import com.nvs.ams.domain.models.enums.HistoryKind;
import com.nvs.ams.domain.models.enums.TicketKind;
import com.nvs.ams.domain.models.enums.TicketScope;
import com.nvs.ams.domain.models.enums.TicketStatus;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.TicketActionRepository;
import com.nvs.ams.infra.repositories.TicketEvidenceRepository;
import com.nvs.ams.infra.repositories.TicketRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.dto.request.DiscardIncidentRequest;
import com.nvs.ams.presentation.dto.request.LinkIncidentRequest;
import com.nvs.ams.presentation.dto.response.IncidentLinkResponse;
import com.nvs.ams.presentation.exception.ApiException;

import lombok.RequiredArgsConstructor;

import static com.nvs.ams.services.support.Rules.allow;
import static com.nvs.ams.services.support.Rules.need;
import static com.nvs.ams.services.support.Rules.requireText;
import static com.nvs.ams.services.support.Rules.text;

/** Vínculo (sempre confirmado por uma pessoa) de chamados a um incidente pai, e descarte de sugestões. */
@Service
@RequiredArgsConstructor
public class IncidentService {

    private static final Set<UserRole> TRIAGE_ROLES = Set.of(UserRole.TRIAGE_AGENT, UserRole.LEADER);
    private static final String NEW_PARENT = "novo";

    private final TicketRepository tickets;
    private final TicketEvidenceRepository evidences;
    private final TicketActionRepository actions;
    private final UserRepository users;
    private final TicketAudit audit;
    private final NotificationService notifications;
    private final Clock clock;

    /**
     * POST /tickets/{id}/children. Se {id} já é um incidente pai, vincula os filhos a ele;
     * se é um chamado comum, cria o incidente pai com {id} e os chamados informados.
     */
    @Transactional
    public IncidentLinkResponse linkChildren(Long userId, String protocol, com.nvs.ams.presentation.dto.request.LinkChildrenRequest body) {
        need(body != null, "Selecione os chamados a vincular.");
        Ticket target = tickets.findByProtocol(text(protocol))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Chamado não encontrado."));
        List<String> childIds = body.childIds() == null ? List.of() : body.childIds();
        if (target.getKind() == TicketKind.INCIDENTE_PAI) {
            return link(userId, new LinkIncidentRequest(childIds, target.getProtocol(), body.justification()));
        }
        List<String> all = new ArrayList<>();
        all.add(target.getProtocol());
        all.addAll(childIds);
        return link(userId, new LinkIncidentRequest(all, NEW_PARENT, body.justification()));
    }

    @Transactional
    public IncidentLinkResponse link(Long userId, LinkIncidentRequest body) {
        User user = findUser(userId);
        allow(user, TRIAGE_ROLES);
        String why = requireText(body.justification(), "Justificativa do vínculo", 10);
        List<String> childIds = distinct(body.childIds());
        need(!childIds.isEmpty(), "Selecione os chamados a vincular.");

        List<Ticket> children = new ArrayList<>();
        for (String id : childIds) {
            Ticket child = tickets.findByProtocol(id).orElse(null);
            need(child != null && child.getKind() == TicketKind.CHAMADO && child.getParent() == null,
                    "Há chamados inexistentes ou já vinculados a um incidente.");
            children.add(child);
        }

        String author = TicketAudit.authorOf(user);
        Ticket first = children.get(0);
        Ticket parent;
        String parentId = text(body.parentId());
        if (NEW_PARENT.equals(parentId)) {
            parent = createParent(user, first, children);
        } else {
            parent = tickets.findByProtocol(parentId)
                    .filter(t -> t.getKind() == TicketKind.INCIDENTE_PAI)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Incidente pai não encontrado."));
        }

        if (!actions.existsByTicketIdAndKind(parent.getId(), ActionKind.GROUP)) {
            TicketAction group = new TicketAction(parent, ActionKind.GROUP, why, author, clock.instant());
            group.setCriterion("Mesma categoria e unidade em janela curta de abertura; confirmação humana.");
            group.setEvidenceNote(evidenceNote(children));
            actions.save(group);
        }

        for (Ticket child : children) {
            child.setParent(parent);
            audit.history(child, author, null, "Vinculado ao incidente " + parent.getProtocol(), why,
                    HistoryKind.LINK);
            notifications.send(TicketAudit.involved(child), "Chamado vinculado a incidente",
                    child.getProtocol() + " foi vinculado a " + parent.getProtocol()
                            + ". Status e prioridade mantidos.", child.getProtocol(), user);
        }
        audit.history(parent, author, null, "Vínculo confirmado",
                children.size() + " chamado(s) vinculado(s): "
                        + children.stream().map(Ticket::getProtocol).collect(Collectors.joining(", "))
                        + ". " + why, HistoryKind.LINK);
        return new IncidentLinkResponse(parent.getProtocol());
    }

    @Transactional
    public void discard(Long userId, DiscardIncidentRequest body) {
        User user = findUser(userId);
        allow(user, TRIAGE_ROLES);
        String why = requireText(body.justification(), "Justificativa do descarte", 10);
        List<Ticket> children = new ArrayList<>();
        for (String id : distinct(body.childIds())) {
            tickets.findByProtocol(id).ifPresent(children::add);
        }
        need(!children.isEmpty(), "Selecione os chamados da sugestão.");

        String author = TicketAudit.authorOf(user);
        for (Ticket child : children) {
            audit.action(child, ActionKind.GROUP_DISMISSED, why, author);
            audit.history(child, author, null, "Sugestão de incidente descartada", why, HistoryKind.LINK);
        }
    }

    private Ticket createParent(User user, Ticket first, List<Ticket> children) {
        Ticket parent = new Ticket();
        parent.setProtocol(String.format("NX-%d-%06d", java.time.Year.now().getValue(),
                tickets.nextProtocolNumber()));
        parent.setKind(TicketKind.INCIDENTE_PAI);
        parent.setTitle("Incidente Pai · falhas de " + first.getCategory().getName()
                + " (" + first.getUnit().getId() + ")");
        parent.setDescription("Incidente pai para acompanhamento conjunto de " + children.size()
                + " chamados de " + first.getCategory().getName() + ".");
        parent.setCategory(first.getCategory());
        parent.setErrorCode("—");
        parent.setImpact("");
        parent.setAffectsOthers(false);
        parent.setScope(TicketScope.THIS);
        parent.setUnit(first.getUnit());
        parent.setDeviceLabel(limit(children.stream().map(Ticket::getDeviceLabel).distinct()
                .collect(Collectors.joining(" / ")), 100));
        parent.setStatus(TicketStatus.OPEN);
        parent.setOpenedAt(clock.instant());
        tickets.save(parent);
        audit.history(parent, TicketAudit.authorOf(user), null, TicketStatus.OPEN.label(),
                "Incidente pai criado a partir de sugestão de agrupamento.", HistoryKind.OPEN);
        return parent;
    }

    private String evidenceNote(List<Ticket> children) {
        List<Long> ids = children.stream().map(Ticket::getId).toList();
        List<TicketEvidence> all = evidences.findByTicketIdInOrderByCreatedAtAscIdAsc(ids);
        return children.stream().map(child -> {
            String names = all.stream()
                    .filter(e -> e.getTicket().getId().equals(child.getId()))
                    .map(TicketEvidence::getName)
                    .collect(Collectors.joining(", "));
            return child.getProtocol() + " (" + (names.isEmpty() ? "sem evidência" : names) + ")";
        }).collect(Collectors.joining("; "));
    }

    private List<String> distinct(List<String> ids) {
        if (ids == null) {
            return List.of();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String id : ids) {
            if (id != null && !id.isBlank()) {
                unique.add(id.trim());
            }
        }
        return new ArrayList<>(unique);
    }

    private static String limit(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private User findUser(Long userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Usuário não encontrado."));
    }
}
