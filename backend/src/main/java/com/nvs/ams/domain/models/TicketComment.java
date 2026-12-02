package com.nvs.ams.domain.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "ticket_comment")
@Getter
@Setter
@NoArgsConstructor
public class TicketComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false, updatable = false)
    private Ticket ticket;

    // Nome de exibição no momento do comentário (auditoria).
    @Column(nullable = false, updatable = false)
    private String author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_user_id", updatable = false)
    private User authorUser;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String text;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public TicketComment(Ticket ticket, String author, User authorUser, String text, Instant createdAt) {
        this.ticket = ticket;
        this.author = author;
        this.authorUser = authorUser;
        this.text = text;
        this.createdAt = createdAt;
    }
}
