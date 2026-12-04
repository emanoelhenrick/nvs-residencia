package com.nvs.ams.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nvs.ams.domain.models.OutbreakConfig;
import com.nvs.ams.domain.models.PriorityMatrixCell;
import com.nvs.ams.domain.models.SlaPolicy;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.Severity;
import com.nvs.ams.domain.models.enums.TicketPriority;
import com.nvs.ams.domain.models.enums.UrgencyLevel;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.OutbreakConfigRepository;
import com.nvs.ams.infra.repositories.PriorityMatrixRepository;
import com.nvs.ams.infra.repositories.SlaPolicyRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.dto.ConfigDtos;
import com.nvs.ams.presentation.exception.ApiException;
import com.nvs.ams.services.support.Dates;

import static com.nvs.ams.services.support.Rules.allow;
import static com.nvs.ams.services.support.Rules.need;

/**
 * Regras editáveis sem mexer em código: matriz de prioridade, prazos de SLA e parâmetros de surto.
 * Os valores ficam em memória e são recarregados após cada alteração (instância única).
 */
@Service
public class ConfigService implements SlaTargets {

    /** Limites de sanidade para os prazos (em minutos). */
    private static final int MAX_TMR_MINUTES = 7 * 24 * 60;
    private static final int MAX_TMS_MINUTES = 30 * 24 * 60;

    private final SlaPolicyRepository slaPolicies;
    private final PriorityMatrixRepository matrix;
    private final OutbreakConfigRepository outbreak;
    private final UserRepository users;
    private final Clock clock;

    private volatile Map<TicketPriority, Duration[]> targetsCache;
    private volatile Map<Severity, Map<UrgencyLevel, TicketPriority>> matrixCache;
    private volatile OutbreakRule outbreakCache;

    public ConfigService(SlaPolicyRepository slaPolicies, PriorityMatrixRepository matrix,
                         OutbreakConfigRepository outbreak, UserRepository users, Clock clock) {
        this.slaPolicies = slaPolicies;
        this.matrix = matrix;
        this.outbreak = outbreak;
        this.users = users;
        this.clock = clock;
    }

    /** Parâmetros de surto em uso. */
    public record OutbreakRule(int minTickets, int windowMinutes) {
        public Duration window() {
            return Duration.ofMinutes(windowMinutes);
        }
    }

    // ───────────────────────── uso interno pelas regras ─────────────────────────

    @Override
    public Duration firstResponse(TicketPriority priority) {
        Duration[] t = targets().get(priority);
        return t == null ? priority.getFirstResponseTarget() : t[0];
    }

    @Override
    public Duration resolution(TicketPriority priority) {
        Duration[] t = targets().get(priority);
        return t == null ? priority.getResolutionTarget() : t[1];
    }

    /** Prioridade pela matriz; sem célula configurada, cai na regra antiga (S2 -> P2). */
    public TicketPriority priorityFor(Severity severity, UrgencyLevel urgency) {
        Map<UrgencyLevel, TicketPriority> row = matrix().get(severity);
        TicketPriority p = row == null ? null : row.get(urgency);
        return p == null ? severity.defaultPriority() : p;
    }

    public OutbreakRule outbreakRule() {
        OutbreakRule rule = outbreakCache;
        if (rule == null) {
            rule = outbreak.findById(OutbreakConfig.SINGLETON_ID)
                    .map(c -> new OutbreakRule(c.getMinTickets(), c.getWindowMinutes()))
                    .orElse(new OutbreakRule(3, 15));
            outbreakCache = rule;
        }
        return rule;
    }

    // ───────────────────────── matriz de prioridade ─────────────────────────

    @Transactional(readOnly = true)
    public ConfigDtos.PriorityMatrix getMatrix(Long userId) {
        // Leitura liberada a qualquer usuário autenticado: o frontend usa estes valores para
        // exibir prazos e prévias. Só o líder altera.
        findUser(userId);
        return matrixDto();
    }

    @Transactional
    public ConfigDtos.PriorityMatrix updateMatrix(Long userId, ConfigDtos.PriorityMatrix body) {
        User user = findUser(userId);
        allow(user, UserRole.LEADER);
        need(body != null && body.cells() != null, "Informe as células da matriz.");
        int expected = Severity.values().length * UrgencyLevel.values().length;
        need(body.cells().size() == expected,
                "A matriz deve ter exatamente " + expected + " células (S1-S4 x HIGH/MEDIUM/LOW).");

        Map<String, TicketPriority> wanted = new java.util.HashMap<>();
        for (ConfigDtos.MatrixCell cell : body.cells()) {
            Severity s = parse(Severity.class, cell.severity(), "Severidade inválida: " + cell.severity());
            UrgencyLevel u = UrgencyLevel.parse(cell.urgency());
            need(u != null, "Urgência inválida: " + cell.urgency());
            TicketPriority p = parse(TicketPriority.class, cell.priority(), "Prioridade inválida: " + cell.priority());
            need(wanted.put(s.name() + ":" + u.name(), p) == null,
                    "Célula repetida: " + s.name() + " x " + u.name() + ".");
        }

        Instant now = clock.instant();
        String by = TicketAudit.authorOf(user);
        List<PriorityMatrixCell> cells = matrix.findAll();
        Set<String> existing = new HashSet<>();
        for (PriorityMatrixCell cell : cells) {
            String key = cell.getSeverity().name() + ":" + cell.getUrgency().name();
            existing.add(key);
            TicketPriority p = wanted.get(key);
            if (p != null && p != cell.getPriority()) {
                cell.setPriority(p);
                cell.setUpdatedAt(now);
                cell.setUpdatedBy(by);
            }
        }
        for (Map.Entry<String, TicketPriority> e : wanted.entrySet()) {
            if (!existing.contains(e.getKey())) {
                String[] parts = e.getKey().split(":");
                PriorityMatrixCell cell = new PriorityMatrixCell();
                cell.setSeverity(Severity.valueOf(parts[0]));
                cell.setUrgency(UrgencyLevel.valueOf(parts[1]));
                cell.setPriority(e.getValue());
                cell.setUpdatedAt(now);
                cell.setUpdatedBy(by);
                matrix.save(cell);
            }
        }
        matrixCache = null;
        return matrixDto();
    }

    // ───────────────────────── prazos de SLA ─────────────────────────

    @Transactional(readOnly = true)
    public ConfigDtos.SlaPolicies getSlaPolicies(Long userId) {
        findUser(userId);
        return policiesDto();
    }

    @Transactional
    public ConfigDtos.SlaPolicies updateSlaPolicies(Long userId, ConfigDtos.SlaPolicies body) {
        User user = findUser(userId);
        allow(user, UserRole.LEADER);
        need(body != null && body.policies() != null && !body.policies().isEmpty(),
                "Informe ao menos uma prioridade.");
        Instant now = clock.instant();
        String by = TicketAudit.authorOf(user);
        Set<TicketPriority> seen = new HashSet<>();
        for (ConfigDtos.SlaPolicyItem item : body.policies()) {
            TicketPriority p = parse(TicketPriority.class, item.priority(), "Prioridade inválida: " + item.priority());
            need(seen.add(p), "Prioridade repetida: " + p.name() + ".");
            Integer tmr = item.tmrMinutes();
            Integer tms = item.tmsMinutes();
            need(tmr != null && tmr > 0 && tmr <= MAX_TMR_MINUTES,
                    p.name() + ": TMR deve estar entre 1 e " + MAX_TMR_MINUTES + " minutos.");
            need(tms != null && tms > 0 && tms <= MAX_TMS_MINUTES,
                    p.name() + ": TMS deve estar entre 1 e " + MAX_TMS_MINUTES + " minutos.");
            need(tms >= tmr, p.name() + ": o TMS não pode ser menor que o TMR.");

            SlaPolicy policy = slaPolicies.findById(p).orElseGet(() -> {
                SlaPolicy created = new SlaPolicy();
                created.setPriority(p);
                created.setCoverage(p.hasContinuousCoverage() ? "24/7" : "Horário comercial");
                return created;
            });
            policy.setTmrMinutes(tmr);
            policy.setTmsMinutes(tms);
            policy.setUpdatedAt(now);
            policy.setUpdatedBy(by);
            slaPolicies.save(policy);
        }
        targetsCache = null;
        return policiesDto();
    }

    // ───────────────────────── surto ─────────────────────────

    @Transactional(readOnly = true)
    public ConfigDtos.Outbreak getOutbreak(Long userId) {
        findUser(userId);
        return outbreakDto();
    }

    @Transactional
    public ConfigDtos.Outbreak updateOutbreak(Long userId, ConfigDtos.Outbreak body) {
        User user = findUser(userId);
        allow(user, UserRole.LEADER);
        need(body != null && body.minTickets() != null && body.minTickets() >= 2 && body.minTickets() <= 50,
                "A quantidade mínima de chamados deve estar entre 2 e 50.");
        need(body.windowMinutes() != null && body.windowMinutes() >= 1 && body.windowMinutes() <= 1440,
                "A janela deve estar entre 1 e 1440 minutos.");
        OutbreakConfig config = outbreak.findById(OutbreakConfig.SINGLETON_ID).orElseGet(() -> {
            OutbreakConfig created = new OutbreakConfig();
            created.setId(OutbreakConfig.SINGLETON_ID);
            return created;
        });
        config.setMinTickets(body.minTickets());
        config.setWindowMinutes(body.windowMinutes());
        config.setUpdatedAt(clock.instant());
        config.setUpdatedBy(TicketAudit.authorOf(user));
        outbreak.save(config);
        outbreakCache = null;
        return outbreakDto();
    }

    // ───────────────────────── apoio ─────────────────────────

    private Map<TicketPriority, Duration[]> targets() {
        Map<TicketPriority, Duration[]> cache = targetsCache;
        if (cache == null) {
            cache = new EnumMap<>(TicketPriority.class);
            for (SlaPolicy p : slaPolicies.findAll()) {
                cache.put(p.getPriority(), new Duration[] {
                        Duration.ofMinutes(p.getTmrMinutes()), Duration.ofMinutes(p.getTmsMinutes())});
            }
            targetsCache = cache;
        }
        return cache;
    }

    private Map<Severity, Map<UrgencyLevel, TicketPriority>> matrix() {
        Map<Severity, Map<UrgencyLevel, TicketPriority>> cache = matrixCache;
        if (cache == null) {
            cache = new EnumMap<>(Severity.class);
            for (PriorityMatrixCell c : matrix.findAll()) {
                cache.computeIfAbsent(c.getSeverity(), k -> new EnumMap<>(UrgencyLevel.class))
                        .put(c.getUrgency(), c.getPriority());
            }
            matrixCache = cache;
        }
        return cache;
    }

    private ConfigDtos.PriorityMatrix matrixDto() {
        List<PriorityMatrixCell> cells = matrix.findAll().stream()
                .sorted(Comparator.comparing((PriorityMatrixCell c) -> c.getSeverity())
                        .thenComparing(PriorityMatrixCell::getUrgency))
                .toList();
        PriorityMatrixCell last = cells.stream()
                .max(Comparator.comparing(PriorityMatrixCell::getUpdatedAt)).orElse(null);
        return new ConfigDtos.PriorityMatrix(
                cells.stream().map(c -> new ConfigDtos.MatrixCell(c.getSeverity().name(),
                        c.getUrgency().name(), c.getPriority().name())).toList(),
                last == null ? null : Dates.iso(last.getUpdatedAt()),
                last == null ? null : last.getUpdatedBy());
    }

    private ConfigDtos.SlaPolicies policiesDto() {
        List<SlaPolicy> list = slaPolicies.findAll().stream()
                .sorted(Comparator.comparing(SlaPolicy::getPriority)).toList();
        SlaPolicy last = list.stream().max(Comparator.comparing(SlaPolicy::getUpdatedAt)).orElse(null);
        return new ConfigDtos.SlaPolicies(
                list.stream().map(p -> new ConfigDtos.SlaPolicyItem(p.getPriority().name(),
                        p.getTmrMinutes(), p.getTmsMinutes(), p.getCoverage())).toList(),
                last == null ? null : Dates.iso(last.getUpdatedAt()),
                last == null ? null : last.getUpdatedBy());
    }

    private ConfigDtos.Outbreak outbreakDto() {
        return outbreak.findById(OutbreakConfig.SINGLETON_ID)
                .map(c -> new ConfigDtos.Outbreak(c.getMinTickets(), c.getWindowMinutes(),
                        Dates.iso(c.getUpdatedAt()), c.getUpdatedBy()))
                .orElse(new ConfigDtos.Outbreak(3, 15, null, null));
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value, String error) {
        try {
            return Enum.valueOf(type, value == null ? "" : value.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, error);
        }
    }

    private User findUser(Long userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Usuário não encontrado."));
    }
}
