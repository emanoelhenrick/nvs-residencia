package com.nvs.ams.domain.models;

import com.nvs.ams.domain.models.enums.Severity;
import com.nvs.ams.domain.models.enums.TicketKind;
import com.nvs.ams.domain.models.enums.TicketPriority;
import com.nvs.ams.domain.models.enums.TicketScope;
import com.nvs.ams.domain.models.enums.TicketStatus;
import com.nvs.ams.domain.models.enums.UrgencyLevel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "ticket", indexes = {
@Index(name = "idx_ticket_status_opened", columnList = "status, opened_at"),
@Index(name = "idx_ticket_category_unit_opened",
columnList = "category_id, unit_id, opened_at")
})
@Getter
@Setter
@NoArgsConstructor
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Ex.: NX-2026-000001 (gerado no service, com sequence do banco). É o "id" exposto ao frontend.
    @Column(nullable = false, unique = true, updatable = false, length = 30)
    private String protocol;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private TicketKind kind = TicketKind.CHAMADO;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(name = "error_code", nullable = false, length = 100)
    private String errorCode = "—";

    @Column(nullable = false, columnDefinition = "text")
    private String impact = "";

    @Column(name = "affects_others", nullable = false)
    private boolean affectsOthers;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TicketScope scope = TicketScope.THIS;

    @Enumerated(EnumType.STRING)
    @Column(length = 2)
    private Severity severity;

    @Column(nullable = false, columnDefinition = "text")
    private String urgency = "";

    // Nível de urgência declarado na triagem; com a severidade, define a prioridade pela matriz.
    @Enumerated(EnumType.STRING)
    @Column(name = "urgency_level", length = 10)
    private UrgencyLevel urgencyLevel;

    // Capturado da sessão, nunca digitado pelo usuário. Nulo no incidente pai.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requester_id", updatable = false)
    private User requester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "unit_id", updatable = false)
    private Unit unit;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id", updatable = false)
    private Device device;

    // Identificador do dispositivo no momento da abertura (ex.: PDV-07).
    @Column(name = "device_label", nullable = false, length = 100)
    private String deviceLabel = "—";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TicketStatus status = TicketStatus.OPEN;

    @Enumerated(EnumType.STRING)
    @Column(length = 2)
    private TicketPriority priority;

    // Responsável atual (N1, especialista ou fornecedor), definido na triagem.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    // Fornecedor envolvido (atribuição direta ou espera por terceiro).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_user_id")
    private User supplierUser;

    // Equipe do responsável (usada nos relatórios de SLA).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_team_id")
    private Team assignedTeam;

    // Incidente pai ao qual este chamado foi vinculado.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Ticket parent;

    @Column(name = "opened_at", nullable = false, updatable = false)
    private Instant openedAt;

    @Column(name = "first_response_at")
    private Instant firstResponseAt;

    @Column(name = "first_response_by")
    private String firstResponseBy;

    @Column(name = "first_response_text", columnDefinition = "text")
    private String firstResponseText;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "closed_auto_at")
    private Instant closedAutoAt;

    @Column(name = "pause_reason", columnDefinition = "text")
    private String pauseReason;

    @Column(name = "sla_paused_at")
    private Instant slaPausedAt;

    @Column(name = "tmr_paused_covered_seconds", nullable = false)
    private long tmrPausedCoveredSeconds;

    @Column(name = "tms_paused_covered_seconds", nullable = false)
    private long tmsPausedCoveredSeconds;

    @Column(name = "tmr_pause_extension_seconds", nullable = false)
    private long tmrPauseExtensionSeconds;

    @Column(name = "tms_pause_extension_seconds", nullable = false)
    private long tmsPauseExtensionSeconds;

    @Column(name = "tmr_pause_eligible", nullable = false)
    private boolean tmrPauseEligible;

    @Column(name = "tms_pause_eligible", nullable = false)
    private boolean tmsPauseEligible;

    @Column(name = "tmr_clock_paused", nullable = false)
    private boolean tmrClockPaused;

    @Column(name = "tms_clock_paused", nullable = false)
    private boolean tmsClockPaused;

    @Column(name = "tmr_alert_sent", nullable = false)
    private boolean tmrAlertSent;

    @Column(name = "tms_alert_sent", nullable = false)
    private boolean tmsAlertSent;

    @PrePersist
    void onCreate() {
        if (this.openedAt == null) {
            this.openedAt = Instant.now();
        }
    }
}
