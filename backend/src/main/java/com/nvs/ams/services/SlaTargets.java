package com.nvs.ams.services;

import java.time.Duration;

import com.nvs.ams.domain.models.enums.TicketPriority;

/** Fonte dos prazos de TMR/TMS por prioridade (padrão do enum ou configuração em banco). */
public interface SlaTargets {

    Duration firstResponse(TicketPriority priority);

    Duration resolution(TicketPriority priority);

    /** Prazos fixos do enum TicketPriority (usados nos testes e como fallback). */
    SlaTargets DEFAULTS = new SlaTargets() {
        @Override
        public Duration firstResponse(TicketPriority priority) {
            return priority.getFirstResponseTarget();
        }

        @Override
        public Duration resolution(TicketPriority priority) {
            return priority.getResolutionTarget();
        }
    };
}
