package com.nvs.ams.domain.models;

import java.time.Instant;

import com.nvs.ams.domain.models.enums.TicketPriority;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Prazos de TMR/TMS de uma prioridade, editáveis pelo líder. */
@Entity
@Table(name = "sla_policy")
@Getter
@Setter
@NoArgsConstructor
public class SlaPolicy {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 2)
    private TicketPriority priority;

    @Column(name = "tmr_minutes", nullable = false)
    private int tmrMinutes;

    @Column(name = "tms_minutes", nullable = false)
    private int tmsMinutes;

    @Column(nullable = false, length = 60)
    private String coverage;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "updated_by")
    private String updatedBy;
}
