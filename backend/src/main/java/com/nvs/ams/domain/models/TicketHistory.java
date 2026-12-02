package com.nvs.ams.domain.models;

import com.nvs.ams.domain.models.enums.HistoryKind;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Linha imutável do histórico do chamado (o ator é guardado como texto de auditoria). */
@Entity
@Table(name = "ticket_history")
@Getter
@Setter
@NoArgsConstructor
public class TicketHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false, updatable = false)
    private Ticket ticket;

    @Column(nullable = false, updatable = false)
    private String author;

    @Column(name = "from_label", updatable = false)
    private String fromLabel;

    @Column(name = "to_label", nullable = false, updatable = false)
    private String toLabel;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private HistoryKind kind;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public TicketHistory(Ticket ticket, String author, String fromLabel, String toLabel,
                         String text, HistoryKind kind, Instant createdAt) {
        this.ticket = ticket;
        this.author = author;
        this.fromLabel = fromLabel;
        this.toLabel = toLabel;
        this.text = text;
        this.kind = kind;
        this.createdAt = createdAt;
    }
}
