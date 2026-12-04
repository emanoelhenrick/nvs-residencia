package com.nvs.ams.domain.models;

import com.nvs.ams.domain.models.enums.EvidenceKind;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Metadados de uma evidência anexada (o frontend envia nome e tamanho do arquivo). */
@Entity
@Table(name = "ticket_evidence")
@Getter
@Setter
@NoArgsConstructor
public class TicketEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false, updatable = false)
    private Ticket ticket;

    @Column(nullable = false, updatable = false)
    private String name;

    @Column(name = "size_kb", nullable = false, updatable = false)
    private int sizeKb;

    @Column(name = "by_name", nullable = false, updatable = false)
    private String byName;

    @Column(nullable = false, updatable = false, length = 500)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private EvidenceKind kind;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public TicketEvidence(Ticket ticket, String name, int sizeKb, String byName, String note,
                          EvidenceKind kind, Instant createdAt) {
        this.ticket = ticket;
        this.name = name;
        this.sizeKb = sizeKb;
        this.byName = byName;
        this.note = note;
        this.kind = kind;
        this.createdAt = createdAt;
    }
}
