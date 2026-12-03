package com.nvs.ams.services;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nvs.ams.domain.models.Category;
import com.nvs.ams.domain.models.Device;
import com.nvs.ams.domain.models.Ticket;
import com.nvs.ams.domain.models.TicketComment;
import com.nvs.ams.domain.models.TicketEvidence;
import com.nvs.ams.domain.models.Unit;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.ActionKind;
import com.nvs.ams.domain.models.enums.EvidenceKind;
import com.nvs.ams.domain.models.enums.HistoryKind;
import com.nvs.ams.domain.models.enums.Severity;
import com.nvs.ams.domain.models.enums.TicketKind;
import com.nvs.ams.domain.models.enums.TicketScope;
import com.nvs.ams.domain.models.enums.TicketStatus;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.CategoryRepository;
import com.nvs.ams.infra.repositories.DeviceRepository;
import com.nvs.ams.infra.repositories.TicketCommentRepository;
import com.nvs.ams.infra.repositories.TicketEvidenceRepository;
import com.nvs.ams.infra.repositories.TicketRepository;
import com.nvs.ams.infra.repositories.UnitRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.infra.repositories.SlaViolationRepository;
import com.nvs.ams.infra.repositories.TeamRepository;
import com.nvs.ams.domain.models.SlaViolation;
import com.nvs.ams.domain.models.Team;
import com.nvs.ams.domain.models.enums.SlaMetric;
import com.nvs.ams.domain.models.enums.TicketPriority;
import com.nvs.ams.domain.models.enums.UrgencyLevel;
import com.nvs.ams.presentation.dto.request.EscalateRequest;
import com.nvs.ams.presentation.dto.request.PriorityRequest;
import com.nvs.ams.presentation.dto.request.CommentRequest;
import com.nvs.ams.presentation.dto.request.CreateTicketRequest;
import com.nvs.ams.presentation.dto.request.EvidenceRequest;
import com.nvs.ams.presentation.dto.request.FileRequest;
import com.nvs.ams.presentation.dto.request.TextRequest;
import com.nvs.ams.presentation.dto.request.TriageRequest;
import com.nvs.ams.presentation.dto.request.WaitRequest;
import com.nvs.ams.presentation.dto.response.TicketResponse;
import com.nvs.ams.presentation.exception.ApiException;
import com.nvs.ams.services.support.Dates;
import com.nvs.ams.services.support.Roles;

import lombok.RequiredArgsConstructor;

import static com.nvs.ams.services.support.Rules.allow;
import static com.nvs.ams.services.support.Rules.need;
import static com.nvs.ams.services.support.Rules.requireText;
import static com.nvs.ams.services.support.Rules.text;

@Service
@RequiredArgsConstructor
public class TicketService {

    /** Categorias que exigem evidência na abertura do chamado. */
    private static final Set<String> EVIDENCE_REQUIRED = Set.of("PDV", "Pagamentos", "Impressora");

    private static final Set<UserRole> TRIAGE_ROLES = Set.of(UserRole.TRIAGE_AGENT, UserRole.LEADER);
    private static final Set<UserRole> OPEN_ROLES =
            Set.of(UserRole.REQUESTER, UserRole.TRIAGE_AGENT, UserRole.SPECIALIST, UserRole.LEADER);
    private static final Set<UserRole> REQUESTER_OR_STAFF =
            Set.of(UserRole.REQUESTER, UserRole.TRIAGE_AGENT, UserRole.SPECIALIST, UserRole.LEADER);
    private static final Set<UserRole> SUPPLIER_OR_STAFF =
            Set.of(UserRole.SUPPLIER, UserRole.TRIAGE_AGENT, UserRole.SPECIALIST, UserRole.LEADER);

    private final TicketRepository tickets;
    private final CategoryRepository categories;
    private final UnitRepository units;
    private final UserRepository users;
    private final DeviceRepository devices;
    private final TicketCommentRepository comments;
    private final TicketEvidenceRepository evidences;
    private final TicketAudit audit;
    private final TicketMapper mapper;
    private final NotificationService notifications;
    private final SlaService slaService;
    private final ConfigService config;
    private final OutbreakService outbreaks;
    private final SlaViolationRepository violations;
    private final TeamRepository teams;
    private final Clock clock;

    // ───────────────────────── consulta ─────────────────────────

    @Transactional(readOnly = true)
    public List<TicketResponse> list(Long userId, TicketQuery query) {
        User user = findUser(userId);
        String search = text(query.search()).toLowerCase(Locale.ROOT);
        Instant from = startOf(query.from());
        Instant to = endOf(query.to());

        List<Ticket> result = tickets.findAll(Sort.by(Sort.Direction.DESC, "openedAt")).stream()
                .filter(t -> visibleTo(user, t))
                .filter(t -> isBlank(query.kind()) || t.getKind().token().equals(query.kind()))
                .filter(t -> isBlank(query.parentId())
                        || (t.getParent() != null && t.getParent().getProtocol().equals(query.parentId())))
                .filter(t -> isBlank(query.unitId()) || t.getUnit().getId().equals(query.unitId()))
                .filter(t -> isBlank(query.status()) || t.getStatus().name().equals(query.status()))
                .filter(t -> isBlank(query.priority())
                        || (t.getPriority() != null && t.getPriority().name().equals(query.priority())))
                .filter(t -> isBlank(query.assignee()) || TicketMapper.assigneeLabel(t).equals(query.assignee()))
                .filter(t -> isBlank(query.category()) || t.getCategory().getName().equals(query.category()))
                .filter(t -> from == null || !t.getOpenedAt().isBefore(from))
                .filter(t -> to == null || !t.getOpenedAt().isAfter(to))
                .filter(t -> search.isEmpty()
                        || t.getProtocol().toLowerCase(Locale.ROOT).contains(search)
                        || t.getTitle().toLowerCase(Locale.ROOT).contains(search)
                        || t.getDescription().toLowerCase(Locale.ROOT).contains(search))
                .toList();
        return mapper.toResponses(result);
    }

    @Transactional(readOnly = true)
    public TicketResponse get(Long userId, String protocol) {
        User user = findUser(userId);
        return mapper.toResponse(loadTicket(user, protocol));
    }

    // ───────────────────────── abertura ─────────────────────────

    @Transactional
    public TicketResponse create(Long userId, Long deviceId, CreateTicketRequest req) {
        User user = findUser(userId);
        allow(user, OPEN_ROLES);

        String unitId = user.getUnit() != null ? user.getUnit().getId() : text(req.unitId());
        need(!unitId.isEmpty(), "Selecione a unidade do chamado.");
        Unit unit = units.findById(unitId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Selecione a unidade do chamado."));

        String categoryName = text(req.category());
        need(!categoryName.isEmpty(), "Informe a categoria.");
        Category category = categories.findByName(categoryName)
                .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Categoria inválida."));

        String description = requireText(req.description(), "Descrição", 10);
        String impact = requireText(req.impact(), "Impacto", 5);
        String errorCode = text(req.errorCode());
        need(!errorCode.isEmpty(), "Informe o código de erro (ou N/A).");
        FileRequest evidence = req.evidence();
        boolean hasEvidence = evidence != null && !text(evidence.name()).isEmpty();
        need(!EVIDENCE_REQUIRED.contains(categoryName) || hasEvidence,
                "Adicione a evidência exigida para esta categoria.");

        String title = text(req.title());
        if (title.isEmpty()) {
            title = description.substring(0, Math.min(60, description.length()));
        }
        title = limit(title, 255);

        Device device = null;
        String deviceLabel = user.getDevice() == null || user.getDevice().isBlank() ? "—" : user.getDevice();
        if (deviceId != null) {
            device = devices.findById(deviceId)
                    .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Dispositivo inválido."));
            need(device.getUnit().getId().equals(unit.getId()),
                    "O dispositivo não pertence à unidade do chamado.");
            deviceLabel = device.getIdentifier();
        }

        boolean affectsOthers = Boolean.TRUE.equals(req.affectsOthers());
        Ticket ticket = new Ticket();
        ticket.setProtocol(generateProtocol());
        ticket.setKind(TicketKind.CHAMADO);
        ticket.setTitle(title);
        ticket.setDescription(description);
        ticket.setCategory(category);
        ticket.setErrorCode(limit(errorCode, 100));
        ticket.setImpact(impact);
        ticket.setAffectsOthers(affectsOthers);
        ticket.setScope(affectsOthers ? TicketScope.OTHERS : TicketScope.THIS);
        ticket.setRequester(user);
        ticket.setUnit(unit);
        ticket.setDevice(device);
        ticket.setDeviceLabel(limit(deviceLabel, 100));
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setOpenedAt(clock.instant());
        tickets.save(ticket);

        if (hasEvidence) {
            pushEvidence(ticket, evidence, user.getName(), EvidenceKind.INICIAL, "foto inicial da operação");
        }
        audit.history(ticket, TicketAudit.authorOf(user), null, TicketStatus.OPEN.label(),
                title + ". Contexto " + unit.getId() + " · " + unit.getCity() + " · "
                        + ticket.getDeviceLabel() + " capturado.", HistoryKind.OPEN);

        notifications.send(notifications.activeWithRole(UserRole.TRIAGE_AGENT),
                "Novo chamado na fila", ticket.getProtocol() + " · " + title + " aguarda triagem.",
                ticket.getProtocol(), user);
        outbreaks.alertIfOutbreakStarted(ticket, user);
        return mapper.toResponse(ticket);
    }

    // ───────────────────────── triagem ─────────────────────────

    @Transactional
    public TicketResponse startTriage(Long userId, String protocol) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        allow(user, TRIAGE_ROLES);
        need(t.getStatus() == TicketStatus.OPEN, "Apenas chamados Abertos podem iniciar a triagem.");
        setStatus(t, user, TicketStatus.IN_TRIAGE, "Triagem iniciada.", HistoryKind.TRIAGE);
        return mapper.toResponse(t);
    }

    @Transactional
    public TicketResponse triage(Long userId, String protocol, TriageRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        allow(user, TRIAGE_ROLES);
        need(t.getStatus() == TicketStatus.OPEN || t.getStatus() == TicketStatus.IN_TRIAGE,
                "O chamado já foi classificado.");
        Severity severity = parseSeverity(body.severity());
        String urgency = requireText(body.urgency(), "Urgência", 10);
        String why = requireText(body.justification(), "Justificativa", 10);
        User assignee = findAssignee(body.assigneeId());

        // A prioridade é calculada pela matriz (RN03/RN04), nunca escolhida. Sem nível de urgência
        // (cliente que só manda o texto livre), aplica-se a urgência Média.
        UrgencyLevel urgencyLevel = UrgencyLevel.parse(body.urgencyLevel());
        need(isBlank(body.urgencyLevel()) || urgencyLevel != null, "Nível de urgência inválido.");
        UrgencyLevel applied = urgencyLevel == null ? UrgencyLevel.MEDIUM : urgencyLevel;

        boolean wasOpen = t.getStatus() == TicketStatus.OPEN;
        t.setSeverity(severity);
        t.setUrgency(urgency);
        t.setUrgencyLevel(urgencyLevel);
        t.setScope(TicketScope.fromToken(text(body.scope())));
        if (t.getPriority() == null) {
            t.setPriority(config.priorityFor(severity, applied));
        }
        t.setTmrAlertSent(false);
        t.setTmsAlertSent(false);
        String matrixNote = "Matriz: " + severity.name() + " x " + applied.label()
                + (urgencyLevel == null ? " (urgência não informada; aplicada Média)" : "")
                + " = " + t.getPriority().name() + ". ";
        if (wasOpen) {
            setStatus(t, user, TicketStatus.IN_TRIAGE,
                    "Classificação: " + severity.name() + "; " + t.getPriority().name() + ". "
                            + matrixNote + why,
                    HistoryKind.TRIAGE);
        } else {
            audit.history(t, TicketAudit.authorOf(user), t.getStatus().label(), t.getStatus().label(),
                    matrixNote + why, HistoryKind.TRIAGE);
        }

        String previous = TicketMapper.assigneeLabel(t);
        t.setAssignee(assignee);
        t.setAssignedTeam(assignee.getTeam());
        if (assignee.getRole() == UserRole.SUPPLIER) {
            t.setSupplierUser(assignee);
        }
        String current = TicketMapper.assigneeLabel(t);
        if (t.getFirstResponseAt() == null) {
            t.setFirstResponseAt(clock.instant());
            t.setFirstResponseBy(user.getName());
            t.setFirstResponseText("Chamado classificado e atribuído a " + current + ".");
        }
        setStatus(t, user, TicketStatus.IN_PROGRESS,
                "Responsável anterior: " + previous + "; novo: " + current + ". " + why
                        + " Primeira resposta registrada.", HistoryKind.ASSIGN);

        notifications.send(List.of(assignee), "Chamado atribuído",
                t.getProtocol() + " foi atribuído a você.", t.getProtocol(), user);
        notifications.send(java.util.Collections.singletonList(t.getRequester()), "Chamado em atendimento",
                t.getProtocol() + " foi classificado (" + severity.name() + "/" + t.getPriority().name()
                        + ") e está em atendimento.", t.getProtocol(), user);
        return mapper.toResponse(t);
    }

    // ───────────────────────── comentários e evidências ─────────────────────────

    @Transactional
    public TicketResponse comment(Long userId, String protocol, CommentRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        need(t.getStatus() != TicketStatus.CLOSED && t.getStatus() != TicketStatus.CANCELLED,
                "Chamados fechados ou cancelados não aceitam comentários.");
        pushComment(t, user, requireText(body.text(), "Comentário", 1), body.evidence());

        List<User> recipients = user.getRole() == UserRole.REQUESTER
                ? java.util.Collections.singletonList(t.getAssignee())
                : java.util.Arrays.asList(t.getRequester(), t.getAssignee());
        notifications.send(recipients, "Novo comentário",
                TicketAudit.commentAuthor(user) + " comentou em " + t.getProtocol() + ".",
                t.getProtocol(), user);
        return mapper.toResponse(t);
    }

    @Transactional
    public TicketResponse attachEvidence(Long userId, String protocol, EvidenceRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        String kindToken = text(body.kind());
        need(kindToken.equals("laudo") || kindToken.equals("complementar"), "Tipo de evidência inválido.");
        need(t.getStatus() != TicketStatus.CLOSED && t.getStatus() != TicketStatus.CANCELLED,
                "Chamado encerrado.");
        boolean laudo = kindToken.equals("laudo");
        if (laudo) {
            allow(user, SUPPLIER_OR_STAFF);
            need(t.getStatus() == TicketStatus.WAITING_THIRD_PARTY,
                    "O laudo só pode ser anexado enquanto o chamado aguarda o fornecedor.");
        }
        FileRequest file = new FileRequest(body.name(), body.sizeKb());
        pushEvidence(t, file, user.getName(), laudo ? EvidenceKind.LAUDO : EvidenceKind.COMPLEMENTAR,
                (laudo ? "laudo recebido de " : "recebida de ") + user.getName());

        notifications.send(TicketAudit.involved(t), "Evidência recebida",
                user.getName() + " anexou " + text(body.name()) + " em " + t.getProtocol() + ".",
                t.getProtocol(), user);
        return mapper.toResponse(t);
    }

    // ───────────────────────── espera, retomada e envio de informação ─────────────────────────

    @Transactional
    public TicketResponse waitFor(Long userId, String protocol, WaitRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        allow(user, Roles.STAFF);
        need(t.getStatus() == TicketStatus.IN_PROGRESS,
                "A espera só pode ser registrada em chamados Em atendimento.");
        String reason = requireText(body.reason(), "Motivo da espera", 10);
        String kind = text(body.kind());
        need(kind.equals("requester") || kind.equals("third-party"), "Estado de espera inválido.");
        boolean thirdParty = kind.equals("third-party");

        if (thirdParty && t.getSupplierUser() == null) {
            User supplier = users.findByCode(text(body.supplierId()))
                    .filter(u -> u.isActive() && u.getRole() == UserRole.SUPPLIER)
                    .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                            "Selecione o fornecedor."));
            t.setSupplierUser(supplier);
        }

        pauseSlaClock(t);
        t.setPauseReason(reason);
        TicketStatus to = thirdParty ? TicketStatus.WAITING_THIRD_PARTY : TicketStatus.WAITING_REQUESTER;
        setStatus(t, user, to, reason + ". Início da pausa " + clockOf(t.getSlaPausedAt())
                + "; fim em aberto. TMS congelado.", HistoryKind.PAUSE);

        notifications.send(java.util.Collections.singletonList(thirdParty ? t.getSupplierUser() : t.getRequester()),
                "Informação solicitada", t.getProtocol() + ": " + reason, t.getProtocol(), user);
        return mapper.toResponse(t);
    }

    @Transactional
    public TicketResponse resume(Long userId, String protocol, TextRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        allow(user, SUPPLIER_OR_STAFF);
        need(t.getStatus() == TicketStatus.WAITING_THIRD_PARTY,
                "Apenas chamados aguardando terceiro/fornecedor podem ser retomados.");
        need(t.getSlaPausedAt() != null
                        && evidences.existsByTicketIdAndCreatedAtGreaterThanEqual(t.getId(), t.getSlaPausedAt()),
                "Nenhuma evidência recebida desde o início da pausa. Anexe o laudo técnico antes de retomar.");
        String why = requireText(body.text(), "Motivo da retomada", 10);

        Instant pausedAt = t.getSlaPausedAt();
        String note = why + ". Motivo preservado: " + t.getPauseReason() + ". Início da pausa "
                + clockOf(pausedAt) + "; fim " + clockOf(clock.instant()) + ".";
        resumeSlaClock(t);
        t.setPauseReason(null);
        setStatus(t, user, TicketStatus.IN_PROGRESS, note, HistoryKind.RESUME);

        notifications.send(TicketAudit.involved(t), "Atendimento retomado",
                t.getProtocol() + " voltou para Em atendimento.", t.getProtocol(), user);
        return mapper.toResponse(t);
    }

    @Transactional
    public TicketResponse sendInfo(Long userId, String protocol, CommentRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        allow(user, REQUESTER_OR_STAFF);
        need(t.getStatus() == TicketStatus.WAITING_REQUESTER,
                "O chamado não aguarda informação do solicitante.");
        String info = requireText(body.text(), "Informação", 10);
        pushComment(t, user, info, body.evidence());

        Instant pausedAt = t.getSlaPausedAt() == null ? clock.instant() : t.getSlaPausedAt();
        String note = "Informação recebida de " + user.getName() + ". Motivo preservado: "
                + t.getPauseReason() + ". Início da pausa " + clockOf(pausedAt)
                + "; fim " + clockOf(clock.instant()) + ".";
        resumeSlaClock(t);
        t.setPauseReason(null);
        setStatus(t, user, TicketStatus.IN_PROGRESS, note, HistoryKind.RESUME);

        notifications.send(java.util.Collections.singletonList(t.getAssignee()), "Atendimento retomado",
                user.getName() + " respondeu em " + t.getProtocol() + ".", t.getProtocol(), user);
        return mapper.toResponse(t);
    }

    // ───────────────────────── ciclo de vida ─────────────────────────

    @Transactional
    public TicketResponse resolve(Long userId, String protocol, TextRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        allow(user, SUPPLIER_OR_STAFF);
        need(t.getStatus() == TicketStatus.IN_PROGRESS, "Apenas chamados Em atendimento podem ser resolvidos.");
        String solution = requireText(body.text(), "Solução aplicada", 10);

        if (t.getSlaPausedAt() != null) {
            resumeSlaClock(t);
        }
        pauseSlaClock(t);
        t.setResolvedAt(clock.instant());
        audit.action(t, ActionKind.RESOLUTION, solution, TicketAudit.authorOf(user));
        setStatus(t, user, TicketStatus.RESOLVED, "Solução registrada: " + solution, HistoryKind.RESOLVE);

        notifications.send(java.util.Collections.singletonList(t.getRequester()), "Chamado resolvido",
                t.getProtocol() + " foi resolvido. Informe se o problema continuar.", t.getProtocol(), user);
        return mapper.toResponse(t);
    }

    @Transactional
    public TicketResponse cancel(Long userId, String protocol, TextRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        allow(user, Roles.STAFF);
        // Cancelamento é para chamado aberto por engano ou duplicado, antes do atendimento.
        need(t.getStatus() == TicketStatus.OPEN || t.getStatus() == TicketStatus.IN_TRIAGE,
                "Apenas chamados Abertos ou Em triagem podem ser cancelados.");
        String why = requireText(body.text(), "Justificativa do cancelamento", 10);

        pauseSlaClock(t);
        t.setPauseReason(null);
        audit.action(t, ActionKind.CANCELLATION, why, TicketAudit.authorOf(user));
        setStatus(t, user, TicketStatus.CANCELLED, "Cancelado: " + why, HistoryKind.CANCEL);

        notifications.send(TicketAudit.involved(t), "Chamado cancelado",
                t.getProtocol() + " foi cancelado.", t.getProtocol(), user);
        return mapper.toResponse(t);
    }

    @Transactional
    public TicketResponse reopen(Long userId, String protocol, TextRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        allow(user, REQUESTER_OR_STAFF);
        need(t.getStatus() == TicketStatus.RESOLVED, "Apenas chamados Resolvidos podem ser reabertos.");
        String why = requireText(body.text(), "Justificativa da reabertura", 10);

        // O relógio permanece pausado (consumo preservado) até o atendimento ser continuado.
        t.setResolvedAt(null);
        t.setTmsAlertSent(false);
        audit.action(t, ActionKind.REOPENING, why, TicketAudit.authorOf(user));
        setStatus(t, user, TicketStatus.REOPENED,
                "Problema continua: " + why + " Solução anterior e SLA consumido preservados.",
                HistoryKind.REOPEN);

        List<User> recipients = new java.util.ArrayList<>(notifications.activeWithRole(UserRole.TRIAGE_AGENT));
        recipients.add(t.getAssignee());
        notifications.send(recipients, "Chamado reaberto",
                t.getProtocol() + " foi reaberto pelo solicitante.", t.getProtocol(), user);
        return mapper.toResponse(t);
    }

    @Transactional
    public TicketResponse continueAttendance(Long userId, String protocol) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        allow(user, Roles.STAFF);
        need(t.getStatus() == TicketStatus.REOPENED,
                "Apenas chamados Reabertos podem ter o atendimento continuado.");
        resumeSlaClock(t);
        setStatus(t, user, TicketStatus.IN_PROGRESS,
                "Atendimento continuado após reabertura. SLA consumido preservado.", HistoryKind.CONTINUE);
        return mapper.toResponse(t);
    }

    @Transactional
    public TicketResponse reassess(Long userId, String protocol, TextRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        allow(user, REQUESTER_OR_STAFF);
        need(t.getStatus().isActive() && t.getStatus() != TicketStatus.OPEN,
                "A reavaliação só é possível após a triagem.");
        String why = requireText(body.text(), "Justificativa", 10);

        audit.action(t, ActionKind.REASSESSMENT, why, TicketAudit.authorOf(user));
        audit.history(t, TicketAudit.authorOf(user), t.getStatus().label(), t.getStatus().label(),
                "Reavaliação de prioridade solicitada: " + why, HistoryKind.REASSESSMENT);

        notifications.send(notifications.activeWithRole(UserRole.TRIAGE_AGENT), "Reavaliação solicitada",
                t.getProtocol() + ": " + why, t.getProtocol(), user);
        return mapper.toResponse(t);
    }

    @Transactional
    public TicketResponse escalate(Long userId, String protocol, EscalateRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        allow(user, Roles.STAFF);
        need(t.getStatus().isActive(), "Apenas chamados ativos podem ter o escalonamento revisado.");
        need(body != null, "Informe a justificativa.");
        String why = requireText(body.text(), "Justificativa da revisão", 10);
        String author = TicketAudit.authorOf(user);

        User target = isBlank(body.assigneeId()) ? null : findAssignee(body.assigneeId());
        Team team = target != null ? target.getTeam()
                : body.teamId() == null ? null
                : teams.findById(body.teamId()).orElseThrow(() ->
                        new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Equipe inválida."));

        audit.action(t, ActionKind.ESCALATION, why, author);
        if (target == null && team == null) {
            // Sem destino: só registra a revisão (comportamento usado pelo frontend atual).
            audit.history(t, author, t.getStatus().label(), t.getStatus().label(),
                    "Revisão de escalonamento registrada: " + why, HistoryKind.ESCALATION);
            notifications.send(notifications.activeWithRole(UserRole.LEADER), "Revisão de escalonamento",
                    t.getProtocol() + ": " + why, t.getProtocol(), user);
            return mapper.toResponse(t);
        }

        String previous = TicketMapper.assigneeLabel(t);
        t.setAssignee(target);
        t.setAssignedTeam(team);
        if (target != null && target.getRole() == UserRole.SUPPLIER) {
            t.setSupplierUser(target);
        }
        String current = TicketMapper.assigneeLabel(t);
        String level = team == null ? "" : " (" + team.getName() + " · " + team.getLevel().name() + ")";
        audit.history(t, author, t.getStatus().label(), t.getStatus().label(),
                "Escalado de " + previous + " para " + current + level + ". " + why, HistoryKind.ESCALATION);

        List<User> recipients = new java.util.ArrayList<>(notifications.activeWithRole(UserRole.LEADER));
        if (target != null) {
            recipients.add(target);
        }
        notifications.send(recipients, "Chamado escalado",
                t.getProtocol() + " foi escalado para " + current + level + ".", t.getProtocol(), user);
        return mapper.toResponse(t);
    }

    /**
     * PUT /tickets/{id}/priority: define ou reavalia a prioridade pela matriz
     * (severidade x urgência), sempre com justificativa. Não aceita prioridade direta.
     */
    @Transactional
    public TicketResponse updatePriority(Long userId, String protocol, PriorityRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        allow(user, TRIAGE_ROLES);
        need(t.getStatus().isActive(), "Apenas chamados ativos podem ter a prioridade reavaliada.");
        need(body != null, "Informe severidade, urgência e justificativa.");
        Severity severity = parseSeverity(body.severity());
        UrgencyLevel urgency = UrgencyLevel.parse(body.urgency());
        need(urgency != null, "Selecione a urgência (alta, média ou baixa).");
        String why = requireText(body.justification(), "Justificativa", 10);

        TicketPriority before = t.getPriority();
        TicketPriority after = config.priorityFor(severity, urgency);
        t.setSeverity(severity);
        t.setUrgencyLevel(urgency);
        if (before != after) {
            t.setPriority(after);
            t.setTmrAlertSent(false);
            t.setTmsAlertSent(false);
        }
        String change = before == null ? "Prioridade definida: " + after.name()
                : before == after ? "Prioridade mantida: " + after.name()
                : "Prioridade reavaliada: " + before.name() + " → " + after.name();
        audit.history(t, TicketAudit.authorOf(user), t.getStatus().label(), t.getStatus().label(),
                change + " (matriz " + severity.name() + " x " + urgency.label() + "). " + why,
                HistoryKind.TRIAGE);

        if (before != after) {
            notifications.send(java.util.Arrays.asList(t.getRequester(), t.getAssignee()),
                    "Prioridade alterada", t.getProtocol() + ": " + change + ".", t.getProtocol(), user);
        }
        return mapper.toResponse(t);
    }

    /**
     * POST /tickets/{id}/close: o solicitante confirma a resolução ou a equipe encerra manualmente.
     * Com SLA violado (RN12) a violação é registrada e a equipe precisa justificar o encerramento.
     */
    @Transactional
    public TicketResponse close(Long userId, String protocol, TextRequest body) {
        User user = findUser(userId);
        Ticket t = loadChamado(user, protocol);
        boolean requester = user.getRole() == UserRole.REQUESTER;
        if (requester) {
            need(t.getRequester() != null && t.getRequester().getId().equals(user.getId()),
                    HttpStatus.FORBIDDEN, "Apenas quem abriu o chamado pode confirmar a resolução.");
        } else {
            allow(user, Roles.STAFF);
        }
        need(t.getStatus() == TicketStatus.RESOLVED, "Apenas chamados Resolvidos podem ser fechados.");
        String note = text(body == null ? null : body.text());

        SlaService.SlaMetrics metrics = slaService.snapshot(t);
        boolean tmrBreached = metrics != null && metrics.tmrBreached();
        boolean tmsBreached = metrics != null && metrics.tmsBreached();
        List<String> breached = new java.util.ArrayList<>();
        if (tmrBreached) {
            breached.add("TMR");
        }
        if (tmsBreached) {
            breached.add("TMS");
        }
        // O solicitante confirma sem justificar; quem é da equipe precisa justificar a violação.
        if (!breached.isEmpty() && !requester) {
            need(note.length() >= 10, "SLA violado (" + String.join(" e ", breached)
                    + "): informe a justificativa do encerramento (mínimo 10 caracteres).");
        }
        if (tmrBreached) {
            recordViolation(t, SlaMetric.TMR, metrics.tmrDeadlineAt());
        }
        if (tmsBreached) {
            recordViolation(t, SlaMetric.TMS, metrics.tmsDeadlineAt());
        }

        StringBuilder text = new StringBuilder(requester
                ? "Resolução confirmada pelo solicitante." : "Encerrado manualmente.");
        if (!note.isEmpty()) {
            text.append(" ").append(note);
        }
        if (!breached.isEmpty()) {
            text.append(" Violação de SLA registrada (").append(String.join(" e ", breached)).append(")")
                    .append(requester ? "; justificativa da equipe pendente." : ".");
        }
        setStatus(t, user, TicketStatus.CLOSED, text.toString(), HistoryKind.CLOSE);

        notifications.send(TicketAudit.involved(t), "Chamado fechado",
                t.getProtocol() + " foi fechado.", t.getProtocol(), user);
        return mapper.toResponse(t);
    }

    /** GET /triage/queue: chamados aguardando triagem, por prioridade (se já houver) e tempo de espera. */
    @Transactional(readOnly = true)
    public List<TicketResponse> triageQueue(Long userId) {
        User user = findUser(userId);
        allow(user, TRIAGE_ROLES);
        List<Ticket> queue = tickets.findByKindAndStatusInOrderByOpenedAtAsc(TicketKind.CHAMADO,
                        List.of(TicketStatus.OPEN, TicketStatus.IN_TRIAGE)).stream()
                .sorted(java.util.Comparator
                        .comparing((Ticket t) -> t.getPriority() == null ? Integer.MAX_VALUE
                                : t.getPriority().ordinal())
                        .thenComparing(Ticket::getOpenedAt))
                .toList();
        return mapper.toResponses(queue);
    }

    /** GET /tickets/{id}/history: histórico completo, do mais recente ao mais antigo. */
    @Transactional(readOnly = true)
    public List<TicketResponse.History> history(Long userId, String protocol) {
        return get(userId, protocol).history();
    }

    private void recordViolation(Ticket t, SlaMetric metric, Instant deadlineAt) {
        if (!violations.existsByTicketIdAndMetricAndDeadlineAt(t.getId(), metric, deadlineAt)) {
            violations.save(new SlaViolation(t, metric, deadlineAt, clock.instant()));
        }
    }

    // ───────────────────────── regras internas ─────────────────────────

    /** Solicitante vê a sua unidade; fornecedor, só o que lhe foi atribuído; demais veem tudo. */
    static boolean visibleTo(User user, Ticket t) {
        return switch (user.getRole()) {
            case REQUESTER -> t.getKind() == TicketKind.CHAMADO && user.getUnit() != null
                    && t.getUnit().getId().equals(user.getUnit().getId());
            case SUPPLIER -> t.getKind() == TicketKind.CHAMADO
                    && ((t.getAssignee() != null && t.getAssignee().getId().equals(user.getId()))
                    || (t.getSupplierUser() != null && t.getSupplierUser().getId().equals(user.getId())));
            default -> true;
        };
    }

    private Ticket loadTicket(User user, String protocol) {
        return tickets.findByProtocol(text(protocol))
                .filter(t -> visibleTo(user, t))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Chamado não encontrado."));
    }

    private Ticket loadChamado(User user, String protocol) {
        Ticket t = loadTicket(user, protocol);
        need(t.getKind() == TicketKind.CHAMADO, "Ação disponível apenas para chamados.");
        return t;
    }

    private User findUser(Long userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Usuário não encontrado."));
    }

    private User findAssignee(String code) {
        return users.findByCode(text(code))
                .filter(u -> u.isActive() && Roles.ASSIGNABLE.contains(u.getRole()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Selecione um responsável válido."));
    }

    private Severity parseSeverity(String value) {
        try {
            return Severity.valueOf(text(value));
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Selecione a severidade.");
        }
    }

    private void setStatus(Ticket t, User user, TicketStatus to, String text, HistoryKind kind) {
        String from = t.getStatus().label();
        t.setStatus(to);
        audit.history(t, TicketAudit.authorOf(user), from, to.label(), text, kind);
    }

    private void pushComment(Ticket t, User user, String text, FileRequest file) {
        comments.save(new TicketComment(t, TicketAudit.commentAuthor(user), user, text, clock.instant()));
        if (file != null && !text(file.name()).isEmpty()) {
            pushEvidence(t, file, user.getName(), EvidenceKind.COMPLEMENTAR, "recebida de " + user.getName());
        }
    }

    private void pushEvidence(Ticket t, FileRequest file, String by, EvidenceKind kind, String note) {
        need(file != null && !text(file.name()).isEmpty(), "Arquivo inválido.");
        int size = file.sizeKb() == null ? 1 : Math.max(1, file.sizeKb());
        evidences.save(new TicketEvidence(t, limit(text(file.name()), 255), size, limit(by, 255),
                limit(note, 500), kind, clock.instant()));
    }

    /** Congela o relógio de SLA (espera, resolução ou cancelamento). Sem efeito se já estiver pausado. */
    private void pauseSlaClock(Ticket ticket) {
        if (ticket.getSlaPausedAt() != null) {
            return;
        }
        SlaService.SlaMetrics metrics = slaService.snapshot(ticket);
        ticket.setTmrClockPaused(ticket.getFirstResponseAt() == null);
        ticket.setTmsClockPaused(ticket.getResolvedAt() == null);
        ticket.setTmrPauseEligible(metrics != null && !metrics.tmrBreached()
                && ticket.getFirstResponseAt() == null);
        ticket.setTmsPauseEligible(metrics != null && !metrics.tmsBreached()
                && ticket.getResolvedAt() == null);
        ticket.setSlaPausedAt(clock.instant());
    }

    /** Retoma o relógio e contabiliza o tempo pausado. */
    private void resumeSlaClock(Ticket ticket) {
        Instant pausedAt = ticket.getSlaPausedAt();
        if (pausedAt == null) {
            return;
        }
        long pausedSeconds = ticket.getPriority() == null ? 0
                : slaService.coveredSecondsBetween(pausedAt, clock.instant(), ticket.getPriority());
        if (ticket.isTmrClockPaused()) {
            ticket.setTmrPausedCoveredSeconds(ticket.getTmrPausedCoveredSeconds() + pausedSeconds);
        }
        if (ticket.isTmsClockPaused()) {
            ticket.setTmsPausedCoveredSeconds(ticket.getTmsPausedCoveredSeconds() + pausedSeconds);
        }
        if (ticket.isTmrPauseEligible()) {
            ticket.setTmrPauseExtensionSeconds(ticket.getTmrPauseExtensionSeconds() + pausedSeconds);
        }
        if (ticket.isTmsPauseEligible()) {
            ticket.setTmsPauseExtensionSeconds(ticket.getTmsPauseExtensionSeconds() + pausedSeconds);
        }
        ticket.setSlaPausedAt(null);
        ticket.setTmrClockPaused(false);
        ticket.setTmsClockPaused(false);
        ticket.setTmrPauseEligible(false);
        ticket.setTmsPauseEligible(false);
    }

    private String clockOf(Instant instant) {
        return Dates.clock(instant, slaService.zone());
    }

    private String generateProtocol() {
        return String.format("NX-%d-%06d", java.time.Year.now().getValue(), tickets.nextProtocolNumber());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String limit(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private Instant startOf(String date) {
        LocalDate parsed = parseDate(date);
        return parsed == null ? null : parsed.atStartOfDay(slaService.zone()).toInstant();
    }

    private Instant endOf(String date) {
        LocalDate parsed = parseDate(date);
        return parsed == null ? null
                : parsed.plusDays(1).atStartOfDay(slaService.zone()).toInstant().minusSeconds(1);
    }

    private LocalDate parseDate(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
