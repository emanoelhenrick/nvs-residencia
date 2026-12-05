package com.nvs.ams.domain.models;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Parâmetros da detecção de surto (linha única, id = 1). */
@Entity
@Table(name = "outbreak_config")
@Getter
@Setter
@NoArgsConstructor
public class OutbreakConfig {

    public static final short SINGLETON_ID = 1;

    @Id
    private Short id;

    @Column(name = "min_tickets", nullable = false)
    private int minTickets;

    @Column(name = "window_minutes", nullable = false)
    private int windowMinutes;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "updated_by")
    private String updatedBy;
}
