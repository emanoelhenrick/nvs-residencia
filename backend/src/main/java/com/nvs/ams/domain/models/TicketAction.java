package com.nvs.ams.domain.models;

import com.nvs.ams.domain.models.enums.ActionKind;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Registro auditável (resolução, cancelamento, reabertura, reavaliação, escalonamento, agrupamento). */
@Entity
@Table(name = "ticket_action")
@Getter
@Setter
@NoArgsConstructor
public class TicketAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false, updatable = false)
    private Ticket ticket;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private ActionKind kind;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String text;

    @Column(nullable = false, updatable = false)
    private String author;

    @Column(updatable = false, columnDefinition = "text")
    private String criterion;

    @Column(name = "evidence_note", updatable = false, columnDefinition = "text")
    private String evidenceNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public TicketAction(Ticket ticket, ActionKind kind, String text, String author, Instant createdAt) {
        this.ticket = ticket;
        this.kind = kind;
        this.text = text;
        this.author = author;
        this.createdAt = createdAt;
    }
}
